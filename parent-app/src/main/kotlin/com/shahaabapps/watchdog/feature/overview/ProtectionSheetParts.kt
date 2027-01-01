package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.AlertSettings
import com.shahaabapps.core.model.MultiWindowBlock
import com.shahaabapps.core.model.ProtectionSettings
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueGreen
import com.shahaabapps.watchdog.feature.focus.HueViolet
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.OpenRow
import com.shahaabapps.watchdog.feature.focus.PickRow
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.SwitchRuleRow

// The parts of the Protection editor: what keeps the app on the phone, the
// new-apps and pop-up choices, and the alert switches. Rules shows each alone.

/** How many alerts a parent can switch. */
internal const val ALERT_COUNT = 6

/** The name of a part inside the sheet that shows every part. */
@Composable
internal fun SheetPartLabel(text: String) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 17.5.sp, lineHeight = 22.sp),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 2.dp).semantics { heading() },
    )
}

/** What one row says under its name when the row is on, and when it is off. */
internal fun pinWords(on: Boolean): String =
    str(if (on) R.string.px_only_a_grown_up_can_take_it_off else R.string.px_anyone_can_remove_okiddo_kids)

internal fun lockWords(on: Boolean): String =
    str(if (on) R.string.px_pages_that_switch_it_off_close else R.string.px_they_can_be_changed)

/**
 * "Keep the app on their phone": removing it needs a PIN, and the phone's
 * settings pages that switch it off are locked. [more] adds rows under the two.
 */
@Composable
internal fun KeepRows(
    blocked: Boolean,
    lockSettings: Boolean,
    onBlocked: (Boolean) -> Unit,
    onLock: (Boolean) -> Unit,
    more: @Composable ColumnScope.() -> Unit = {},
) {
    ListCard {
        SwitchRuleRow(
            icon = OkIcons.Key,
            hue = HueYellow,
            title = str(R.string.px_needs_a_pin_to_remove),
            subtitle = pinWords(blocked),
            checked = blocked,
            onChange = onBlocked,
            modifier = Modifier.tourTarget("prot.uninstall"),
        )
        RuleDivider()
        SwitchRuleRow(
            icon = OkIcons.Lock,
            hue = HueBlue,
            title = str(R.string.px_lock_the_phone_settings),
            subtitle = lockWords(lockSettings),
            checked = lockSettings,
            onChange = onLock,
            modifier = Modifier.tourTarget("prot.lock"),
        )
        more()
    }
}

/** The name of the new-apps choice in use: "Wait for you". */
internal fun newAppsName(settings: ProtectionSettings): String = str(
    when {
        !settings.blockNewApps -> R.string.px_open_right_away
        settings.newAppsBlocked -> R.string.px_wait_for_you
        else -> R.string.px_open_with_screenshots
    },
)

/** "When a new app is installed": it waits for the parent, opens with screenshots, or opens right away. */
@Composable
internal fun NewAppsPicker(
    blockNewApps: Boolean,
    newAppsBlocked: Boolean,
    onChoose: (block: Boolean, closed: Boolean) -> Unit,
    onOpenInstallGuard: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        PickRow(
            title = str(R.string.px_wait_for_you),
            subtitle = str(R.string.px_closed_until_you_decide),
            selected = blockNewApps && newAppsBlocked,
            onClick = { onChoose(true, true) },
        )
        PickRow(
            title = str(R.string.px_open_with_screenshots),
            subtitle = str(R.string.px_they_work_and_you_get_one_a_minute),
            selected = blockNewApps && !newAppsBlocked,
            onClick = { onChoose(true, false) },
        )
        PickRow(
            title = str(R.string.px_open_right_away),
            subtitle = str(R.string.p_they_work_straight_away_with_no),
            selected = !blockNewApps,
            onClick = { onChoose(false, false) },
        )
        if (onOpenInstallGuard != null) {
            OpenRow(
                icon = OkIcons.Box,
                hue = HueYellow,
                title = str(R.string.px_downloaded_files),
                subtitle = str(R.string.p_approve_or_block_them_before_they),
                onClick = onOpenInstallGuard,
            )
        }
    }
}

/** The name of a pop-up choice: "Closed at rest times". */
internal fun popupsName(block: MultiWindowBlock): String = str(
    when (block) {
        MultiWindowBlock.ALWAYS -> R.string.px_always_closed
        MultiWindowBlock.FOCUS -> R.string.px_closed_at_rest_times
        MultiWindowBlock.OFF -> R.string.px_allowed
    },
)

/** "Pop-ups and split screen": one row per choice, the strictest first, the one in use picked out. */
@Composable
internal fun MultiWindowBlockPicker(value: MultiWindowBlock, modifier: Modifier = Modifier, onSelect: (MultiWindowBlock) -> Unit) {
    val options = listOf(
        MultiWindowBlock.ALWAYS to R.string.px_no_small_windows_at_all,
        MultiWindowBlock.FOCUS to R.string.px_fine_the_rest_of_the_day,
        MultiWindowBlock.OFF to R.string.px_a_small_window_can_cover_a_closed_app,
    )
    Column(modifier = modifier) {
        options.forEach { (option, words) ->
            PickRow(title = popupsName(option), subtitle = str(words), selected = option == value, onClick = { onSelect(option) })
        }
    }
}

/** How many of the six alerts are on. */
internal fun alertsOn(alerts: AlertSettings): Int =
    listOf(
        alerts.protectionOff, alerts.clockChanged, alerts.fakeGps, alerts.travel,
        alerts.noCheckIn, alerts.blockedApps, alerts.suspiciousSites,
    ).count { it }

/** "Tell me when": the six alerts a parent can switch, each with its icon. */
@Composable
internal fun AlertSwitches(alerts: AlertSettings, modifier: Modifier = Modifier, onChange: (AlertSettings) -> Unit) {
    ListCard(modifier) {
        SwitchRuleRow(
            OkIcons.Alert,
            HueYellow,
            str(R.string.px_something_is_switched_off),
            str(R.string.px_closing_apps_screen_time_or_staying_installed),
            alerts.protectionOff,
            { onChange(alerts.copy(protectionOff = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Clock,
            HueBlue,
            str(R.string.px_the_date_or_time_is_changed),
            str(R.string.px_a_way_around_limits),
            alerts.clockChanged,
            { onChange(alerts.copy(clockChanged = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Mask,
            HueViolet,
            str(R.string.px_a_fake_location_is_used),
            str(R.string.px_an_app_that_invents_positions),
            alerts.fakeGps,
            { onChange(alerts.copy(fakeGps = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Plane,
            HueBlue,
            str(R.string.px_the_phone_is_travelling),
            str(R.string.px_two_hours_in_another_time_zone),
            alerts.travel,
            { onChange(alerts.copy(travel = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Wifi,
            HueGreen,
            str(R.string.px_the_phone_goes_quiet),
            str(R.string.px_no_word_for_3_hours_and_when_it_is_back),
            alerts.noCheckIn,
            { onChange(alerts.copy(noCheckIn = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Lock,
            HueBlue,
            str(R.string.px_a_closed_app_is_tried),
            str(R.string.qr_with_the_number_of_tries),
            alerts.blockedApps,
            { onChange(alerts.copy(blockedApps = it)) },
        )
        RuleDivider()
        SwitchRuleRow(
            OkIcons.Globe,
            HueViolet,
            str(R.string.px_a_proxy_or_anonymiser_is_opened),
            str(R.string.px_a_way_around_the_web_filter_on_a_computer),
            alerts.suspiciousSites,
            { onChange(alerts.copy(suspiciousSites = it)) },
        )
    }
}
