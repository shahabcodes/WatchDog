package com.shahaabapps.watchdog.feature.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.ui.WeekendChoice
import com.shahaabapps.watchdog.ui.shell.ConfirmSheet
import com.shahaabapps.watchdog.ui.shell.FamilyGroup
import com.shahaabapps.watchdog.ui.shell.FamilyRow
import com.shahaabapps.watchdog.ui.shell.GroupTitle
import com.shahaabapps.watchdog.ui.shell.NoticeSheet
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
    /** Opens the subscription page; null where there is none to open (not the Google Play version), and then the row is left out. */
    onOpenSubscription: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()
    val resetMessage by viewModel.resetMessage.collectAsStateWithLifecycle()
    val sendingReset by viewModel.sendingReset.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val twoStep by viewModel.twoStep.collectAsStateWithLifecycle()
    // Coming back from the two-step pages, the line under their row is read again.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshTwoStep()
        onPauseOrDispose { }
    }
    // "What's new" is its own page, opened from Help and from the version line at the foot.
    var whatsNew by rememberSaveable { mutableStateOf(false) }
    if (whatsNew) {
        BackHandler { whatsNew = false }
        WhatsNewScreen(onBack = { whatsNew = false })
        return
    }
    val resetSentTo by viewModel.resetSentTo.collectAsStateWithLifecycle()
    resetSentTo?.let {
        ResetSentScreen(it, viewModel)
        return
    }
    val version = appVersion()

    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_settings), onBack = onBack) { ShowMeHowButton(FeatureGuides.SETTINGS) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard {
                Column(Modifier.tourTarget("settings.appearance"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle(str(R.string.px_look))
                    val modes = ThemeMode.entries
                    val names = listOf(
                        str(R.string.settings_language_auto),
                        str(com.shahaabapps.core.ui.R.string.ui_theme_light),
                        str(com.shahaabapps.core.ui.R.string.ui_theme_dark),
                    )
                    CupertinoSegmentedControl(
                        options = modes.map { names[it.ordinal] },
                        selectedIndex = modes.indexOf(mode),
                        onSelect = { viewModel.setThemeMode(modes[it]) },
                        modifier = Modifier.fillMaxWidth().padding(top = AFTER_TITLE),
                    )
                    CardNote(str(R.string.px_auto_follows_the_phones_light_or))
                }
                Column(Modifier.tourTarget("settings.mapStyle"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle(str(R.string.p_map))
                    MapStyleChips(selected = mapStyle, onSelect = viewModel::setMapStyle)
                }
            }

            SettingsCard(bottom = AFTER_LAST_NOTE) {
                GroupTitle(str(R.string.settings_language))
                LanguagePicker()
                GroupTitle(str(R.string.settings_text_size))
                TextSizePicker()
                GroupTitle(str(R.string.settings_weekend))
                WeekendPicker(viewModel::weekendChanged)
            }

            viewModel.uid?.let { uid ->
                FamilyGroup(title = str(R.string.al_app_lock)) { AppLockRow(uid) }
            }

            if (viewModel.email != null) {
                FamilyGroup(title = str(R.string.p_account)) {
                    FamilyRow(
                        OkIcons.Key, str(R.string.px_two_step_sign_in), twoStepLine(twoStep), onOpenSecurity,
                        Modifier.tourTarget("settings.twoFactor"),
                    )
                    FamilyRow(
                        OkIcons.Lock, str(R.string.p_change_password), "", onOpenChangePassword,
                        Modifier.tourTarget("settings.password"),
                    )
                    FamilyRow(
                        OkIcons.Mail,
                        if (sendingReset) str(R.string.p_sending_reset_link) else str(R.string.px_reset_password_by_email),
                        viewModel.email.orEmpty(),
                        { if (!sendingReset) confirmReset = true },
                        Modifier.tourTarget("settings.reset"),
                    )
                }
            }

            if (onOpenSubscription != null) {
                FamilyGroup(title = str(R.string.py_subscription)) {
                    FamilyRow(
                        OkIcons.Star, str(R.string.py_okiddo_subscription), str(R.string.py_for_the_google_play_version),
                        onOpenSubscription,
                    )
                }
            }

            FamilyGroup(title = str(R.string.p_help)) {
                // The walk-through first; the chapter guide stays as the reference.
                FamilyRow(
                    OkIcons.Tour, str(R.string.p_show_me_how_it_works), str(R.string.p_a_short_tour_on_the_real_screens), onOpenGuide,
                    Modifier.tourTarget("settings.guide"),
                )
                FamilyRow(
                    OkIcons.Book, str(R.string.px_guide), str(R.string.px_every_screen_in_short_chapters), onReadGuide,
                    Modifier.tourTarget("settings.readGuide"),
                )
                FamilyRow(
                    OkIcons.Gift, str(com.shahaabapps.core.ui.R.string.ui_whats_new),
                    version?.let { str(com.shahaabapps.core.ui.R.string.ui_version_x, it) }.orEmpty(),
                    { whatsNew = true },
                )
                FamilyRow(
                    OkIcons.Log, str(R.string.px_help_report), str(R.string.px_a_log_for_fixing_problems), onOpenDiagnostics,
                    Modifier.tourTarget("settings.diagnostics"),
                )
            }

            // Asks first: one stray tap signed out straight away.
            OkSoftButton(str(R.string.p_sign_out), { confirmSignOut = true }, Modifier.tourTarget("settings.signout"))
            if (viewModel.email != null) {
                Text(
                    str(R.string.p_delete_account),
                    style = OkType.button.copy(fontSize = 17.sp),
                    color = AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(Shapes.secondButton)
                        .clickable(role = Role.Button, onClick = onOpenDeleteAccount)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(),
                )
            }

            VersionLine(version, Modifier.tourTarget("settings.about"))
        }
    }

    if (confirmSignOut) {
        ConfirmSheet(
            title = str(R.string.p_sign_out_2),
            message = str(R.string.p_this_phone_stops_getting_alerts_2),
            confirmText = str(R.string.p_sign_out),
            onConfirm = { confirmSignOut = false; viewModel.signOut() },
            onDismiss = { confirmSignOut = false },
            keepText = str(R.string.px_stay_signed_in),
        )
    }

    if (confirmReset) {
        ConfirmSheet(
            title = str(R.string.p_reset_password_2),
            message = str(R.string.p_well_email_a_password_reset_link, viewModel.email),
            confirmText = str(R.string.p_send_link),
            onConfirm = { confirmReset = false; viewModel.sendPasswordReset() },
            onDismiss = { confirmReset = false },
            keepText = str(R.string.p_cancel),
            danger = false,
        )
    }

    WeekendMoveDialogs(viewModel)

    resetMessage?.let { message ->
        NoticeSheet(title = str(R.string.p_password_reset), message = message, onDismiss = viewModel::clearResetMessage)
    }
}

/** The installed version's name, as the phone reports it; null if it cannot be read. */
@Composable
private fun appVersion(): String? {
    val context = LocalContext.current
    return remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
}

/** "On, 7 backup codes left", "On", "Off"; nothing until it has been read. */
private fun twoStepLine(line: TwoStepLine?): String = when {
    line == null -> ""
    !line.on -> str(R.string.py_off)
    line.codesLeft != null -> str(R.string.py_on_x_backup_codes_left, line.codesLeft)
    else -> str(R.string.py_on)
}

/** The foot of Settings, in small grey words: "Okiddo 0.1.409", then whose maps these are. */
@Composable
private fun VersionLine(version: String?, modifier: Modifier = Modifier) {
    val name = listOfNotNull(str(R.string.p_okiddo), version).joinToString(" ")
    Text(
        str(R.string.qk_set_x_maps_credit, name),
        style = VERSION_TEXT,
        color = AppTheme.colors.secondaryLabel,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
    )
}

/** A white card holding one or more named choices, one under the other. */
@Composable
private fun SettingsCard(bottom: Dp = AFTER_LAST_CONTROL, content: @Composable () -> Unit) {
    FamilyGroup(divided = false) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp, bottom = bottom)) { content() }
    }
}

/** What a choice does, in second text under it. */
@Composable
private fun CardNote(text: String) {
    Text(text, style = NOTE_TEXT, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = AFTER_TITLE))
}

/** The map styles as chips in one row that scrolls from one edge of the card to the other, Auto first. */
@Composable
private fun MapStyleChips(selected: MapStyle, onSelect: (MapStyle) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(top = AFTER_TITLE)
            .toCardEdges()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = CARD_SIDE, vertical = CHIP_ROW_GAP)
            .selectableGroup(),
    ) {
        // Chosen is navy with white words (the other way round on dark), like every other chip.
        val chosenFill = MaterialTheme.colorScheme.onBackground
        val chosenInk = AppTheme.colors.groupedBackground
        MAP_STYLES.forEach { style ->
            val on = style == selected
            Text(
                style.label,
                style = CHIP_TEXT,
                color = if (on) chosenInk else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(CHIP)
                    .background(if (on) chosenFill else AppTheme.colors.card)
                    .then(if (on) Modifier else Modifier.border(1.5.dp, AppTheme.colors.strongLine, CHIP))
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(style) })
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp)
                    .wrapContentHeight(),
            )
        }
    }
}

/** Widens a row by the card's side padding on both sides, so what scrolls in it runs under the card's edges. */
private fun Modifier.toCardEdges(): Modifier = layout { measurable, constraints ->
    val side = CARD_SIDE.roundToPx()
    val wide = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * side else constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = wide))
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
    layout(width, placeable.height) { placeable.place((width - placeable.width) / 2, 0) }
}

/** Auto (the phone's language), English or Arabic. Okiddo opens again so every page follows the choice. */
@Composable
private fun LanguagePicker() {
    val context = LocalContext.current
    val current = remember { AppText.language(context) }
    val auto = str(R.string.settings_language_auto)
    val choices = listOf(AppText.AUTO to auto, AppText.ENGLISH to "English", AppText.ARABIC to "العربية")
    ChoiceSegments(choices, current, str(R.string.qk_set_auto_follows_the_phone)) { changeLanguage(context, it) }
}

/** Normal or Large, for every text in Okiddo. */
@Composable
private fun TextSizePicker() {
    val context = LocalContext.current
    val choices = listOf(false to str(R.string.settings_text_normal), true to str(R.string.settings_text_large))
    ChoiceSegments(choices, AppLook.largeText, note = null) { AppLook.chooseLargeText(context, it) }
}

/** Which two days are the weekend: school days are the others. [onChanged] hears the days before and after a choice. */
@Composable
private fun WeekendPicker(onChanged: (oldWeekend: Set<Int>, newWeekend: Set<Int>) -> Unit) {
    val context = LocalContext.current
    val choices = listOf(
        WeekendChoice.AUTO to str(R.string.settings_language_auto),
        WeekendChoice.FRI_SAT to str(R.string.settings_weekend_fri_sat),
        WeekendChoice.SAT_SUN to str(R.string.settings_weekend_sat_sun),
    )
    val days = weekendName()
    val note = if (AppLook.weekend == WeekendChoice.AUTO) {
        str(R.string.settings_weekend_auto_note, days)
    } else {
        str(R.string.qk_set_school_days_follow_it)
    }
    ChoiceSegments(choices, AppLook.weekend, note) { choice ->
        val before = AppLook.weekendDays()
        AppLook.chooseWeekend(context, choice)
        OkToasts.show(str(R.string.qk_set_weekend_is_x, weekendName()))
        // School times already saved keep their days: the parent is asked whether they should follow.
        onChanged(before, AppLook.weekendDays())
    }
}

/** The weekend in force, in words: "Friday and Saturday", or "Saturday and Sunday". */
private fun weekendName(): String =
    if (IsoDays.FRIDAY in AppLook.weekendDays()) str(R.string.settings_fri_and_sat) else str(R.string.settings_sat_and_sun)

/** Two or three choices side by side where exactly one is chosen, with a line under them saying what the choice does. */
@Composable
private fun <T> ChoiceSegments(choices: List<Pair<T, String>>, current: T, note: String?, onPick: (T) -> Unit) {
    CupertinoSegmentedControl(
        options = choices.map { it.second },
        selectedIndex = choices.indexOfFirst { it.first == current }.coerceAtLeast(0),
        onSelect = { index -> choices[index].first.let { if (it != current) onPick(it) } },
        modifier = Modifier.fillMaxWidth().padding(top = AFTER_TITLE),
    )
    if (note != null) CardNote(note)
}

/** Saves the language and opens Okiddo again on Settings, so no page is left in the old one. */
private fun changeLanguage(context: Context, tag: String) {
    AppText.setLanguage(context, tag)
    val restart = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    ReturnToSettings.ask(restart)
    context.startActivity(restart)
    Runtime.getRuntime().exit(0)
}

private val CHIP = RoundedCornerShape(16.dp)

/** A card's own side padding, which the map chips scroll across. */
private val CARD_SIDE = 16.dp

/** Added over the 8 dp between a card's parts, so a control sits 12 dp under its title and a note 12 dp under its control. */
private val AFTER_TITLE = 4.dp

/** Under a card's last control, over the card's own 6 dp: 16 dp to its edge. */
private val AFTER_LAST_CONTROL = 10.dp

/** Under a card's last note, over the card's own 6 dp: 26 dp to its edge, as the design leaves under a closing line. */
private val AFTER_LAST_NOTE = 20.dp

/** Above and under the map chips, inside the row that scrolls. */
private val CHIP_ROW_GAP = 2.dp

/** The map styles in the order of the chips: Auto first, as it is the one that follows the day. */
private val MAP_STYLES = listOf(MapStyle.AUTO) + MapStyle.entries.filter { it != MapStyle.AUTO }
private val NOTE_TEXT = OkType.body.copy(lineHeight = 24.sp)
private val VERSION_TEXT = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp)
private val CHIP_TEXT = OkType.small.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
