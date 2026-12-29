package com.shahaabapps.shield.feature.status

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupArea
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.enforcement.SetupItem
import com.shahaabapps.shield.enforcement.SetupWhy
import com.shahaabapps.shield.enforcement.rememberBlockingSetupItems
import com.shahaabapps.shield.enforcement.rememberPhoneProblemItems
import com.shahaabapps.shield.enforcement.rememberUninstallSetupItems
import com.shahaabapps.shield.location.rememberAlertsSetupItems
import com.shahaabapps.shield.location.rememberBatterySetupItems
import com.shahaabapps.shield.location.rememberLocationSetupItems
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.TextThenAction

private val LIGHT = 13.dp
private val ROW_GAP = 14.dp
private val ROW_SIDE = 16.dp
private val SEGMENT_HEIGHT = 10.dp
private const val NEUTRAL_ALPHA = 0.4f

/**
 * Protection setup as one list: how many steps are left, a strip with one piece
 * per step, then a row for each check with its light and its button.
 * [onDone] draws a "Done" button; leave it out where there is no page to close.
 */
@Composable
fun SetupList(modifier: Modifier = Modifier, onDone: (() -> Unit)? = null) {
    val items = rememberSetupItems()
    var why by remember { mutableStateOf<SetupWhy?>(null) }
    why?.let { WhyDialog(it, onClose = { why = null }) }

    val counted = items.filter { it.counted }
    val left = stepsOff(items)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            leftTitle(left),
            style = OkType.headline,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(str(R.string.kq_for_grown_ups_together), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        SetupSegments(counted.map { it.on == true })
        Column(modifier = Modifier.fillMaxWidth().clip(Shapes.listCard).background(AppTheme.colors.card)) {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        color = AppTheme.colors.separator,
                        modifier = Modifier.padding(start = ROW_SIDE + LIGHT + ROW_GAP),
                    )
                }
                SetupItemRow(item, onWhy = { why = item.why })
            }
        }
        if (onDone != null) CupertinoPrimaryButton(text = str(R.string.k_done), onClick = onDone)
    }
}

/** Only what is known to be off is "left": the same steps Home counts. */
private fun stepsOff(items: List<SetupItem>): Int = items.count { it.counted && it.on == false }

/**
 * The heading's number, for a row that points here. Null when no step is off
 * but one can't be told yet: that is not "everything is on".
 */
@Composable
fun rememberSetupStepsLeft(): Int? {
    val items = rememberSetupItems()
    val left = stepsOff(items)
    return if (left == 0 && items.any { it.counted && it.on == null }) null else left
}

private fun leftTitle(left: Int): String = when (left) {
    0 -> str(R.string.kq_all_on)
    1 -> str(R.string.kq_left_one)
    else -> str(R.string.kq_left_many, left.toString())
}

/**
 * Every area's rows, areas that still need a grown-up first (most important
 * first), finished ones after: the order the setup cards were in.
 */
@Composable
private fun rememberSetupItems(): List<SetupItem> {
    val context = LocalContext.current
    val protectionVm: ProtectionStatusViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val uninstallWanted = SetupChecks.uninstallWanted(context, protection.uninstallBlocked)
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose { }
    }
    val open = remember(resumes, uninstallWanted) { SetupChecks.openAreas(context, uninstallWanted) }

    val uninstall = rememberUninstallSetupItems(protectionVm)
    val phone = rememberPhoneProblemItems()
    val blocking = rememberBlockingSetupItems()
    val location = rememberLocationSetupItems()
    val alerts = rememberAlertsSetupItems()
    val battery = rememberBatterySetupItems()
    return SetupArea.entries.sortedBy { it !in open }.flatMap { area ->
        when (area) {
            SetupArea.UNINSTALL -> uninstall
            SetupArea.PHONE -> phone
            SetupArea.BLOCKING -> blocking
            SetupArea.LOCATION -> location
            SetupArea.ALERTS -> alerts
            SetupArea.BATTERY -> battery
        }
    }
}

/** One piece per counted step, filled once that step is on. The heading already says the number. */
@Composable
private fun SetupSegments(done: List<Boolean>) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        done.forEach { on ->
            Box(
                Modifier
                    .weight(1f)
                    .height(SEGMENT_HEIGHT)
                    .clip(CircleShape)
                    .background(if (on) AppTheme.colors.primary else AppTheme.colors.separator),
            )
        }
    }
}

@Composable
private fun SetupItemRow(item: SetupItem, onWhy: () -> Unit) {
    // The light is colour only, so the words say it too for a screen reader.
    val state = when {
        item.on == true -> str(R.string.k_on)
        item.on == false && item.counted -> str(R.string.kq_not_on)
        else -> null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = ROW_SIDE, vertical = 11.dp),
    ) {
        SetupLight(item)
        TextThenAction(
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = if (state != null) Modifier.semantics { stateDescription = state } else Modifier,
                ) {
                    Text(item.title, style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                    item.reason?.let { Text(it, style = OkType.small, color = AppTheme.colors.secondaryLabel) }
                }
            },
            action = if (hasButton(item)) {
                { RowButton(item, onWhy) }
            } else {
                null
            },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Whether the row has its own button, or is on with something for "Why" to explain. */
private fun hasButton(item: SetupItem): Boolean = item.action != null || (item.on == true && item.why != null)

/** The row's own button; with none, "Why". */
@Composable
private fun RowButton(item: SetupItem, onWhy: () -> Unit) {
    val action = item.action
    if (action != null) {
        SetupActionButton(action.label, onClick = action.run)
    } else {
        SetupActionButton(str(R.string.kq_why), onClick = onWhy)
    }
}

/** Green when on, red when a counted step is off, grey for a nice-to-have or what can't be checked. */
@Composable
private fun SetupLight(item: SetupItem) {
    val color = when {
        item.on == true -> AppTheme.colors.success
        item.on == false && item.counted -> AppTheme.colors.destructive
        else -> AppTheme.colors.secondaryLabel.copy(alpha = NEUTRAL_ALPHA)
    }
    Box(Modifier.size(LIGHT).clip(CircleShape).background(color))
}

/** Reading only: closing it agrees to nothing and opens nothing. */
@Composable
private fun WhyDialog(why: SetupWhy, onClose: () -> Unit) {
    AppDialog(onDismiss = onClose, title = why.title, dismissText = str(R.string.k_close)) {
        Text(
            why.body,
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
