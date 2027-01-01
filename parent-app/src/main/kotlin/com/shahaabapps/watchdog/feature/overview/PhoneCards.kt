package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.model.TrackingMode
import com.shahaabapps.core.ui.components.CupertinoSegmentedControl
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind

/** A white card with its heading inside it, as the Phone page's parts are drawn. */
@Composable
internal fun PhoneSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            title,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp).heightIn(min = 42.dp).wrapContentHeight().semantics { heading() },
        )
        content()
    }
}

/** One number about the phone on a white tile: its picture, the number, and two short lines under it. */
@Composable
internal fun PhoneStat(
    icon: ImageVector,
    tint: Color,
    value: String,
    lines: List<String>,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    /** What a tap opens ("Battery, hour by hour"); null when there is nothing to open. */
    opens: String? = null,
    onClick: () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .pressBounce(interaction, enabled = opens != null)
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = opens != null,
                role = Role.Button,
                onClickLabel = opens,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) { }
            .padding(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(30.dp))
        Text(value, style = STAT_NUMBER, color = valueColor)
        lines.forEach { Text(it, style = STAT_LINE, color = AppTheme.colors.secondaryLabel) }
    }
}

/**
 * A line over a pale fill of its own colour: the day's battery, or the hours'
 * temperature. [values] run from 0 (the foot) to 1 (the top), oldest first.
 */
@Composable
internal fun Spark(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    if (values.size < 2) return
    Canvas(modifier.fillMaxWidth().aspectRatio(SPARK_WIDTH / SPARK_HEIGHT).clearAndSetSemantics { }) {
        val unit = size.width / SPARK_WIDTH
        val step = size.width / (values.size - 1)
        val points = values.mapIndexed { i, v ->
            Offset(i * step, (SPARK_HEIGHT - SPARK_FOOT - v.coerceIn(0f, 1f) * (SPARK_HEIGHT - SPARK_HEAD)) * unit)
        }
        val fill = Path().apply {
            moveTo(0f, size.height)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(fill, color.copy(alpha = SPARK_FILL))
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(line, color, style = Stroke(width = SPARK_STROKE * unit, cap = StrokeCap.Square, join = StrokeJoin.Bevel))
    }
}

/** The three words under a chart: where it starts, what it is, and "Now". */
@Composable
internal fun SparkAxis(start: String, name: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        listOf(start, name, str(R.string.px_now)).forEach {
            Text(it, style = STAT_LINE, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** A line of a "hour by hour" sheet: the hour, and what was read then. */
@Composable
internal fun HourRow(time: String, value: String, first: Boolean) {
    Column {
        if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)) {
            Text(time, style = ROW_TITLE, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(value, style = ROW_TITLE, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** A short line on a soft panel, with a tick when all is well and a warning sign when it is not. */
@Composable
internal fun PhoneNote(ok: Boolean, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.field)
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            if (ok) OkIcons.Check else OkIcons.Alert,
            contentDescription = null,
            tint = if (ok) AppTheme.colors.success else AppTheme.colors.warn,
            modifier = Modifier.size(26.dp),
        )
        Text(text, style = NOTE, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
    }
}

/** How exactly the phone follows the child: three choices and what the chosen one costs. */
@Composable
internal fun TrackingCard(
    mode: TrackingMode,
    onSelect: (TrackingMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val desc = when (mode) {
        TrackingMode.SAVER -> str(R.string.px_lowest_battery_use)
        TrackingMode.ADAPTIVE -> str(R.string.px_precise_while_moving)
        TrackingMode.HIGH -> str(R.string.p_most_precise_everywhere_uses_the)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CupertinoSegmentedControl(
            options = listOf(str(R.string.px_exact), str(R.string.p_balanced), str(R.string.p_saver)),
            selectedIndex = TRACKING_ORDER.indexOf(mode).coerceAtLeast(0),
            onSelect = { onSelect(TRACKING_ORDER[it]) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            desc,
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
    }
}

/** The order the three ways are offered in: the most exact first. */
private val TRACKING_ORDER = listOf(TrackingMode.HIGH, TrackingMode.ADAPTIVE, TrackingMode.SAVER)

/** What the child has let Okiddo Kids do on the phone: a dot for each, and "Request" where it is off. */
@Composable
internal fun PermissionsCard(
    perms: DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
    childName: String,
    onRequest: (String) -> Unit,
) {
    val locationLabel = when {
        perms.locationAlways -> ""
        perms.location -> str(R.string.p_while_in_use_only)
        else -> str(R.string.p_off)
    }
    // The walk-through points at the first "Request" (rows in display order).
    val firstMissing = listOf(
        "accessibility" to perms.accessibility,
        "usageAccess" to perms.usageAccess,
        "location" to perms.locationAlways,
        "battery" to perms.batteryUnrestricted,
        "notifications" to perms.notifications,
        "fullScreenAlarm" to perms.fullScreenAlarm,
        "admin" to (perms.adminActive || !uninstallWanted),
        "storage" to (perms.storageAccess || !showStorage),
    ).firstOrNull { !it.second }?.first
    val kind = perms.deviceKind ?: LocalDeviceKind.current
    if (kind == DeviceKind.COMPUTER) return ComputerRows(perms)
    val name = phoneOf(childName, kind)
    CompositionLocalProvider(LocalFirstMissingPerm provides firstMissing, LocalPhoneName provides name) {
        PermRow(
            str(R.string.px_closing_apps),
            perms.accessibility,
            str(R.string.p_off_blocking_screenshots_wont_work),
            "accessibility",
            onRequest,
            first = true,
        )
        PermRow(str(R.string.px_screen_time), perms.usageAccess, str(R.string.p_off_screen_time_wont_be_tracked), "usageAccess", onRequest)
        PermRow(str(R.string.px_location_all_the_time), perms.locationAlways, locationLabel, "location", onRequest)
        PermRow(
            str(R.string.px_running_in_the_background),
            perms.batteryUnrestricted,
            str(R.string.p_off_okiddo_kids_may_be_stopped),
            "battery",
            onRequest,
        )
        PermRow(str(R.string.p_notifications), perms.notifications, str(R.string.p_off), "notifications", onRequest)
        PermRow(
            str(R.string.px_full_screen_ring),
            perms.fullScreenAlarm,
            str(R.string.p_off_ring_device_wont_show_full),
            "fullScreenAlarm",
            onRequest,
        )
        PermRow(
            str(R.string.px_staying_installed),
            ok = perms.adminActive || !uninstallWanted,
            // Off by choice isn't "granted": a grey dot, and nothing to ask for.
            neutral = !perms.adminActive && !uninstallWanted,
            detail = if (uninstallWanted) str(R.string.p_off_okiddo_kids_can_be_uninstalled) else str(R.string.p_not_in_use_turned_off_in),
            permKey = "admin",
            onRequest = onRequest,
        )
        bootRow(perms.startsOnBoot)?.let { BootStartRow(it) }
        if (showStorage) {
            PermRow(
                str(R.string.p_install_control_file_access),
                perms.storageAccess,
                str(R.string.p_off_app_install_blocking_wont_work),
                "storage",
                onRequest,
            )
        }
    }
}

/** The same for a computer, where nothing needs to be allowed and nothing can be asked for: what works, and what keeps it there. */
@Composable
private fun ComputerRows(perms: DevicePermissions) {
    val none: (String) -> Unit = {}
    val off = str(R.string.p_off)
    PermRow(str(R.string.px_closing_apps), perms.accessibility, off, "", none, first = true)
    PermRow(str(R.string.px_screen_time), perms.usageAccess, off, "", none)
    PermRow(str(R.string.p_notifications), perms.notifications, off, "", none)
    PermRow(str(R.string.px_staying_installed), perms.adminActive, str(R.string.pw_their_account_is_an_administrator), "", none)
    bootRow(perms.startsOnBoot)?.let { BootStartRow(it, str(R.string.pw_starting_with_the_computer)) }
}

/** The "Starting with the phone" row: whether it is on, and what its being off costs ("" while on). */
internal data class BootRow(val on: Boolean, val detail: String)

/** The row for what the phone said about starting after a restart; null (no row) when it has not said. */
internal fun bootRow(startsOnBoot: Boolean?): BootRow? =
    startsOnBoot?.let { on -> BootRow(on, if (on) "" else str(R.string.pd2_off_may_not_start_after_restart)) }

/** "Starting with the phone": a dot and, while off, what that costs. Nothing to ask the child for, so no button. */
@Composable
private fun BootStartRow(row: BootRow, title: String = str(R.string.pd2_starting_with_the_phone)) {
    Column {
        RowLine()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
        ) {
            Led(if (row.on) LED_ON else AppTheme.colors.strongLine, if (row.on) str(R.string.p_on) else str(R.string.p_off))
            Column(Modifier.weight(1f)) {
                Text(title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onSurface)
                if (row.detail.isNotEmpty()) {
                    Text(row.detail, style = ROW_DETAIL, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

/** What could switch Okiddo Kids off without anyone asking: the clock, a fake place, a computer. */
@Composable
internal fun RisksCard(perms: DevicePermissions) {
    RiskRow(
        str(R.string.px_date_and_time),
        if (perms.clockOk) str(R.string.px_automatic) else str(R.string.px_changed_by_hand),
        perms.clockOk,
        howToFix(if (perms.deviceKind == DeviceKind.COMPUTER) ProtectionGap.PC_CLOCK else ProtectionGap.CLOCK),
        first = true,
    )
    if (perms.deviceKind == DeviceKind.COMPUTER) return
    RiskRow(
        str(R.string.px_fake_location_app),
        if (perms.gpsGenuine) str(R.string.px_none_found) else str(R.string.px_one_is_in_use),
        perms.gpsGenuine,
        howToFix(ProtectionGap.FAKE_GPS),
    )
    RiskRow(
        str(R.string.px_usb_debugging),
        if (perms.adbOff) str(R.string.p_off) else str(R.string.px_on_a_computer_could_switch),
        perms.adbOff,
        howToFix(ProtectionGap.USB_DEBUGGING),
    )
}

@Composable
private fun RiskRow(title: String, detail: String, ok: Boolean, steps: String?, first: Boolean = false) {
    var open by remember(title, ok) { mutableStateOf(false) }
    Column {
        if (!first) RowLine()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
        ) {
            Led(if (ok) LED_ON else LED_BAD, if (ok) str(R.string.px_all_well) else str(R.string.px_needs_a_look))
            Column(Modifier.weight(1f)) {
                Text(title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onSurface)
                Text(detail, style = ROW_DETAIL, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
            }
            if (!ok && steps != null && !open) MiniButton(str(R.string.p_how_to_fix), str(R.string.p_how_to_fix)) { open = true }
        }
        if (open && steps != null) {
            Text(
                steps,
                style = ROW_DETAIL,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(start = LED_ROOM, bottom = 10.dp),
            )
        }
    }
}

/** How many of the permissions listed on the Phone screen are missing. */
internal fun missingPermissionCount(
    perms: DevicePermissions,
    showStorage: Boolean,
    uninstallWanted: Boolean,
): Int = listOf(
    perms.locationAlways,
    perms.adminActive || !uninstallWanted,
    perms.accessibility,
    perms.usageAccess,
    perms.notifications,
    perms.batteryUnrestricted,
    perms.fullScreenAlarm,
    perms.storageAccess || !showStorage,
).count { !it }

/** The permission key whose "Request" the walk-through spotlights (the first missing one). */
private val LocalFirstMissingPerm = staticCompositionLocalOf<String?> { null }

/** "Leo's phone", for the note under a sent request. */
private val LocalPhoneName = staticCompositionLocalOf { str(R.string.pa_the_phone) }

@Composable
private fun PermRow(
    title: String,
    ok: Boolean,
    /** What its being off costs, shown only while it is off. */
    detail: String,
    /** What is asked for; empty when it can't be asked for from here, and there is no button. */
    permKey: String,
    onRequest: (String) -> Unit,
    /** Not in use by choice: neither a problem nor "granted". */
    neutral: Boolean = false,
    first: Boolean = false,
) {
    var requested by remember(permKey, ok) { mutableStateOf(false) }
    Column {
        if (!first) RowLine()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 10.dp),
        ) {
            Led(
                if (ok && !neutral) LED_ON else AppTheme.colors.strongLine,
                when {
                    neutral -> str(R.string.p_not_in_use)
                    ok -> str(R.string.p_granted)
                    else -> str(R.string.p_not_granted)
                },
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = ROW_TITLE, color = MaterialTheme.colorScheme.onSurface)
                if ((!ok || neutral) && detail.isNotEmpty()) {
                    Text(detail, style = ROW_DETAIL, color = AppTheme.colors.secondaryLabel, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (!ok && permKey.isNotEmpty()) {
                MiniButton(
                    text = if (requested) str(R.string.p_requested) else str(R.string.p_request),
                    description = if (requested) str(R.string.pa_x_requested, title) else str(R.string.p_request_x, title.lowercase()),
                    enabled = !requested,
                    modifier = if (LocalFirstMissingPerm.current == permKey) Modifier.tourTarget("home.permRequest") else Modifier,
                    onClick = { requested = true; onRequest(permKey) },
                )
            }
        }
        if (requested) {
            // What happens next: "Requested" alone left the parent wondering.
            Text(
                str(R.string.p_sent_x_will_get_a_notification_to, LocalPhoneName.current.replaceFirstChar { it.uppercase() }),
                style = ROW_DETAIL,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(start = LED_ROOM, bottom = 10.dp),
            )
        }
    }
}

/** The round dot at the start of a row: green when it is as it should be. */
@Composable
private fun Led(color: Color, description: String) {
    Box(
        Modifier
            .padding(horizontal = 15.dp)
            .size(13.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = description },
    )
}

/** The hairline between two rows of a card, starting under the words. */
@Composable
private fun RowLine() {
    Box(Modifier.padding(start = 60.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
}

/** The small soft button at the end of a row: "Request", "How to fix". A real 48dp target. */
@Composable
private fun MiniButton(
    text: String,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pressBounce(interaction, enabled)
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.soft)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 15.dp),
    ) {
        Text(
            text,
            style = OkType.label.copy(fontSize = 15.sp),
            color = if (enabled) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
            maxLines = 1,
        )
    }
}

private val STAT_NUMBER = OkType.bigNumber.copy(fontSize = 36.sp, lineHeight = 38.sp, fontWeight = OkWeight.Title)
private val STAT_LINE = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.5.sp, fontWeight = FontWeight.Normal)
private val ROW_TITLE = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp)
private val ROW_DETAIL = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
private val NOTE = OkType.body.copy(fontSize = 15.sp, lineHeight = 20.5.sp)
private val LED_ON = Color(0xFF1FAF73)
private val LED_BAD = Color(0xFFE8513B)

/** The dot, its room on both sides and the gap after it: where a row's words start. */
private val LED_ROOM = 57.dp

// The chart is drawn on the design's 346 x 92 grid and scaled to the width it is given.
private const val SPARK_WIDTH = 346f
private const val SPARK_HEIGHT = 92f
private const val SPARK_FOOT = 6f
private const val SPARK_HEAD = 14f
private const val SPARK_STROKE = 4f
private const val SPARK_FILL = 0.16f
