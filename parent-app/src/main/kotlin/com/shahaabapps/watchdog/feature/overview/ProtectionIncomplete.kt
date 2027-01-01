package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.alerts.NoticeLine
import com.shahaabapps.watchdog.feature.alerts.NoticeRow
import com.shahaabapps.watchdog.feature.home.gapTitle
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind

/** One protection that's off on the child's phone, and what fixes it. */
internal enum class ProtectionGap(val text: String, val requestKey: String? = null) {
    UNINSTALL(str(R.string.p_uninstall_protection_is_off_so), "admin"),
    ACCESSIBILITY(str(R.string.p_app_blocking_accessibility_is_off), "accessibility"),
    USAGE_ACCESS(str(R.string.p_screen_time_tracking_usage_access), "usageAccess"),
    CLOCK(str(R.string.p_the_date_or_time_was_changed_by)),
    FAKE_GPS(str(R.string.p_a_fake_location_app_is_being_used)),
    USB_DEBUGGING(str(R.string.p_usb_debugging_is_on_so_a_computer)),

    /** On a computer: what keeps Okiddo Kids there is that the child is no administrator of it. */
    PC_ADMIN(str(R.string.pw_an_administrator_can_remove_it)),
    PC_CLOCK(str(R.string.p_the_date_or_time_was_changed_by)),
}

/** Protections that are off on the child's phone, worst first. */
internal fun protectionGaps(
    perms: DevicePermissions,
    uninstallWanted: Boolean,
): List<ProtectionGap> = buildList {
    if (perms.deviceKind == DeviceKind.COMPUTER) {
        // Whatever the parent set: there is no PIN to ask for on a computer.
        if (!perms.adminActive) add(ProtectionGap.PC_ADMIN)
        if (!perms.clockOk) add(ProtectionGap.PC_CLOCK)
        return@buildList
    }
    if (uninstallWanted && !perms.adminActive) add(ProtectionGap.UNINSTALL)
    if (!perms.accessibility) add(ProtectionGap.ACCESSIBILITY)
    if (!perms.usageAccess) add(ProtectionGap.USAGE_ACCESS)
    if (!perms.clockOk) add(ProtectionGap.CLOCK)
    if (!perms.gpsGenuine) add(ProtectionGap.FAKE_GPS)
    if (!perms.adbOff) add(ProtectionGap.USB_DEBUGGING)
}

/** The same list as text. */
internal fun missingProtections(
    perms: DevicePermissions,
    uninstallWanted: Boolean,
): List<String> = protectionGaps(perms, uninstallWanted).map { it.text }

/** What the link under [gap] says (null: the fix is explained, not requested). */
private fun askLabel(gap: ProtectionGap, phone: String): String? = when (gap) {
    ProtectionGap.UNINSTALL -> str(R.string.p_ask_x_to_turn_on_uninstall, phone)
    ProtectionGap.ACCESSIBILITY -> str(R.string.p_ask_x_to_turn_on_app_blocking, phone)
    ProtectionGap.USAGE_ACCESS -> str(R.string.p_ask_x_to_turn_on_screen_time, phone)
    else -> null
}

/** How to fix a gap that can't be requested from here. */
internal fun howToFix(gap: ProtectionGap): String? = when (gap) {
    ProtectionGap.CLOCK -> str(R.string.p_on_their_phone_settings_system)
    ProtectionGap.FAKE_GPS -> str(R.string.p_on_their_phone_uninstall_the_fake)
    ProtectionGap.USB_DEBUGGING -> str(R.string.p_on_their_phone_settings_system_2)
    ProtectionGap.PC_ADMIN -> str(R.string.pw_make_it_a_standard_account)
    ProtectionGap.PC_CLOCK -> str(R.string.pw_set_the_time_automatically)
    else -> null
}

/** Under a gap's name: whose device it is on, and what it lets happen where the name does not say it. */
private fun gapLine(gap: ProtectionGap, phone: String): String = when (gap) {
    ProtectionGap.UNINSTALL, ProtectionGap.PC_ADMIN -> str(R.string.qn_x_okiddo_kids_can_be_removed, phone)
    ProtectionGap.USB_DEBUGGING -> str(R.string.qn_x_a_computer_could_switch_okiddo_kids_off, phone)
    else -> phone
}

/**
 * Each missing protection on a row of its own, straight on the child's page, with "How to fix":
 * a sheet that says what is wrong and how to put it right, with an "Ask … to turn on …" button
 * where the phone can be asked from here.
 */
@Composable
internal fun GapRows(childName: String, gaps: List<ProtectionGap>, onRequest: (String) -> Unit, modifier: Modifier = Modifier) {
    val phone = phoneOf(childName, LocalDeviceKind.current)
    var open by rememberSaveable { mutableStateOf<ProtectionGap?>(null) }
    // What the phone was asked for since this page opened: it is not asked twice.
    val asked = remember(childName) { mutableStateListOf<ProtectionGap>() }
    Column(modifier) {
        gaps.forEachIndexed { index, gap ->
            if (index > 0) NoticeLine()
            // USB debugging has its own mark, as on Home and in the Inbox.
            val icon = if (gap == ProtectionGap.USB_DEBUGGING) OkIcons.Usb else OkIcons.Alert
            NoticeRow(icon, gapTitle(gap), gapLine(gap, phone)) { open = gap }
        }
    }
    // Once it is put right its row goes, and its sheet with it.
    open?.takeIf { it in gaps }?.let { gap ->
        GapSheet(
            gap = gap,
            phone = phone,
            asked = gap in asked,
            onAsk = { key ->
                asked += gap
                onRequest(key)
            },
            onDismiss = { open = null },
        )
    }
}

/** What is wrong, how to put it right, and the button that asks the phone where that is possible. */
@Composable
private fun GapSheet(gap: ProtectionGap, phone: String, asked: Boolean, onAsk: (key: String) -> Unit, onDismiss: () -> Unit) {
    OkSheet(gapTitle(gap), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val steps = howToFix(gap) ?: str(R.string.p_most_fixes_are_in_okiddo_kids_on_x, phone)
            Text(gap.text, style = OkType.body, color = MaterialTheme.colorScheme.onSurface)
            Text(steps, style = OkType.body, color = AppTheme.colors.secondaryLabel)
            val ask = askLabel(gap, phone)
            val key = gap.requestKey
            if (ask != null && key != null) {
                if (asked) {
                    val sent = str(R.string.p_asked_x_will_get_a_notification_to, phone)
                    Text(sent, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                } else {
                    OkButton(ask, { onAsk(key) }, big = false)
                }
            }
            OkSoftButton(str(R.string.p_done), onDismiss)
        }
    }
}
