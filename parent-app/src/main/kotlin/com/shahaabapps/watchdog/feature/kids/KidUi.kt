package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.MergeState
import kotlinx.coroutines.delay

/**
 * One answer in a list: a face or an icon, a title and a line under it. The chosen one sits on pale
 * blue with a thick blue ring at its end; the others show no mark. [multi] rows have tick boxes, always shown.
 */
@Composable
internal fun ChoiceRow(
    text: String,
    sub: String?,
    selected: Boolean,
    multi: Boolean = false,
    leading: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(CHOICE)
            .background(if (selected) AppTheme.colors.soft else AppTheme.colors.card)
            .selectable(selected = selected, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(text, style = OkType.label, fontWeight = OkWeight.Title, color = MaterialTheme.colorScheme.onSurface)
            if (sub != null) Text(sub, style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        if (multi) {
            Icon(
                if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (selected) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Box(Modifier.size(24.dp).then(if (selected) Modifier.border(7.5.dp, AppTheme.colors.accent, CircleShape) else Modifier))
        }
    }
}

private val CHOICE = RoundedCornerShape(20.dp)

/** "Whose device is this?", asked after a pairing: the children it could belong to, and what each answer does. */
class WhoseDeviceAsk(val kids: List<KidView>, val onPick: (KidView) -> Unit, val onNewChild: () -> Unit)

/**
 * Where "Whose device is this?" waits to be asked. While an add-a-child page is open ([pages] of
 * them) it asks the question as a page of that flow; anywhere else it is asked in a sheet.
 */
object WhoseDevice {
    var ask: WhoseDeviceAsk? by mutableStateOf(null)
    var pages: Int by mutableIntStateOf(0)
}

/** How long the sheet waits for an add-a-child page to take the question, before asking it itself. */
private const val SHEET_WAITS_MS = 150L

/**
 * After pairing: is the new device a new child, or another device of one already here? Inside the
 * add flow this is a page of that flow ([WhoseDevice]); the sheet is only for a pairing that ends
 * while another page is open.
 */
@Composable
fun AnotherPhoneDialog(
    kids: List<KidView>,
    onPick: (KidView) -> Unit,
    onNewChild: () -> Unit,
) {
    SideEffect { WhoseDevice.ask = WhoseDeviceAsk(kids, onPick, onNewChild) }
    DisposableEffect(Unit) { onDispose { WhoseDevice.ask = null } }
    var waited by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SHEET_WAITS_MS)
        waited = true
    }
    if (WhoseDevice.pages > 0 || !waited) return
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    // Closing the sheet without choosing leaves it as a new child, as "A new child" does.
    OkSheet(str(R.string.p_whose_device_is_this), onNewChild) {
        Text(
            str(R.string.p_it_is_linked_another_device_of_a),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        WhoseDeviceChoices(kids, picked) { picked = it }
        Spacer(Modifier.height(16.dp))
        OkButton(
            str(R.string.p_t_continue),
            onClick = {
                val kid = kids.firstOrNull { it.key == picked }
                if (kid != null) onPick(kid) else onNewChild()
            },
        )
    }
}

/**
 * The answers to "Whose device is this?": a new child, or another device for one already here.
 * [picked] is that child's key; null is a new child.
 */
@Composable
fun WhoseDeviceChoices(kids: List<KidView>, picked: String?, onPicked: (String?) -> Unit) {
    val chosen = picked?.takeIf { key -> kids.any { it.key == key } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(8.dp)
            .selectableGroup(),
    ) {
        ChoiceRow(
            str(R.string.p_a_new_child),
            str(R.string.qu_first_rules_come_next),
            chosen == null,
            leading = { PlusMark(chosen == null) },
        ) { onPicked(null) }
        kids.forEach { kid ->
            ChoiceRow(
                str(R.string.p_another_device_for_x, kid.name),
                kid.describe(),
                chosen == kid.key,
                leading = { ChildFace(kid.name, kid.key, size = 42.dp) },
            ) { onPicked(kid.key) }
        }
    }
}

/** The "+" in front of "A new child"; white once the row under it is pale blue. */
@Composable
private fun PlusMark(selected: Boolean) {
    val ground = if (selected) AppTheme.colors.card else AppTheme.colors.soft
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp).clip(CircleShape).background(ground)) {
        Icon(OkIcons.Plus, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
    }
}

/** Progress and outcome of a merge. "Done" is a passing note; with [donePage] it is a page of its own, so nothing is said here. */
@Composable
fun MergeStateDialog(state: MergeState, onDismiss: () -> Unit, donePage: Boolean = false) {
    if (donePage && state is MergeState.Done) return
    when (state) {
        MergeState.Working -> AppDialog(
            onDismiss = { },
            title = str(R.string.p_joining),
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLoader(size = 22.dp)
                Text(str(R.string.p_copying_the_rules_to_every_device))
            }
        }
        is MergeState.Done -> LaunchedEffect(state) {
            OkToasts.show(str(R.string.qu_x_s_devices_are_one_child_now, state.name))
            onDismiss()
        }
        is MergeState.Error -> AppDialog(
            onDismiss = onDismiss,
            title = str(R.string.p_couldnt_join_them),
            dismissText = "OK",
        ) {
            Text(state.message, style = MaterialTheme.typography.bodyMedium)
        }
        MergeState.Idle -> Unit
    }
}

/** A heading for a merged child's phones on the Children screen. */
@Composable
fun PhoneLine(label: String, online: Boolean, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
        Text(
            "  · " + if (online) str(R.string.p_online) else str(R.string.p_offline),
            style = MaterialTheme.typography.bodySmall,
            color = if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
        )
    }
}
