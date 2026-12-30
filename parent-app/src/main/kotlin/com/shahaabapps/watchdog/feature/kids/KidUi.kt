package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.MergeState
import kotlinx.coroutines.delay

/**
 * One answer in a list: a face or an icon, a title, a line under it, and a mark
 * at the end. The chosen one sits on pale blue. [multi] marks are tick boxes.
 */
@Composable
private fun ChoiceRow(
    text: String,
    sub: String?,
    selected: Boolean,
    multi: Boolean = false,
    leading: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (selected) AppTheme.colors.selected else AppTheme.colors.card)
            .selectable(selected = selected, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(text, style = OkType.label, fontWeight = OkWeight.Title, color = MaterialTheme.colorScheme.onSurface)
            if (sub != null) Text(sub, style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        Icon(
            // Tick boxes where several can be picked, round buttons where one is.
            when {
                multi && selected -> Icons.Filled.CheckBox
                multi -> Icons.Filled.CheckBoxOutlineBlank
                selected -> Icons.Filled.RadioButtonChecked
                else -> Icons.Filled.RadioButtonUnchecked
            },
            contentDescription = null,
            tint = if (selected) AppTheme.colors.accent else AppTheme.colors.separator,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** What a child's devices are today, under their name: "Pixel 7a now", "2 devices now". */
internal fun KidView.describe(): String =
    if (merged) str(R.string.p_x_devices_now, phones.size) else str(R.string.pb_x_now, phoneLabel(phones.first(), phones))

/** The heading of the join sheet: "Do both belong to Leo?" for two, "Do they all belong to Leo?" for more. */
internal fun joinTitle(chosen: Int, name: String): String = when {
    chosen < 2 -> str(R.string.p_join_devices)
    name.isBlank() -> if (chosen == 2) str(R.string.p_do_both_belong_to_one_child) else str(R.string.p_do_they_all_belong_to_one_child)
    chosen == 2 -> str(R.string.p_do_both_belong_to_x, name)
    else -> str(R.string.p_do_they_all_belong_to_x, name)
}

/** What joining replaces on the other devices; null [preview] is still being counted. */
internal fun joinNote(preview: MergePreview?): String = when {
    preview == null -> str(R.string.p_checking_what_changes)
    preview.rulesChanged == 0 && preview.placesChanged == 0 -> str(R.string.p_the_other_devices_rules_and_places)
    else -> str(R.string.pb_on_the_other_devices_x_and_x, rulesCount(preview.rulesChanged), placesCount(preview.placesChanged))
}

/**
 * Joining devices: pick the ones that are really one child, whose rules to keep,
 * and the name. [preview] counts what the others lose (null while counting).
 */
@Composable
fun MergePhonesDialog(
    kids: List<KidView>,
    preview: MergePreview?,
    onPreview: (keepFrom: String, others: List<String>) -> Unit,
    onMerge: (keepFrom: String, others: List<String>, name: String) -> Unit,
    onDismiss: () -> Unit,
    preselected: Set<String> = emptySet(),
) {
    var picked by remember { mutableStateOf(preselected) }
    var keep by remember { mutableStateOf<String?>(preselected.firstOrNull()) }
    var name by remember { mutableStateOf(kids.firstOrNull { it.key in preselected }?.name.orEmpty()) }
    val chosen = kids.filter { it.key in picked }
    val keepKid = chosen.firstOrNull { it.key == keep } ?: chosen.firstOrNull()
    val ready = chosen.size >= 2 && keepKid != null && name.isNotBlank()
    val others = chosen.filter { it.key != keepKid?.key }.flatMap { it.phoneIds }
    LaunchedEffect(keepKid?.key, others) {
        if (keepKid != null && others.isNotEmpty()) onPreview(keepKid.phoneIds.first(), others)
    }

    OkSheet(joinTitle(chosen.size, name.trim()), onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                str(R.string.p_join_them_and_they_show_as_one),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            kids.forEach { kid ->
                val face = @Composable { ChildFace(kid.name, kid.key, size = 40.dp) }
                ChoiceRow(kid.name, kid.describe(), kid.key in picked, multi = true, leading = face) {
                    picked = if (kid.key in picked) picked - kid.key else picked + kid.key
                    if (keep == null || keep !in picked) keep = picked.firstOrNull()
                    if (name.isBlank()) name = kid.name
                }
            }
            if (chosen.size >= 2) {
                Text(
                    str(R.string.p_keep_the_rules_from),
                    style = OkType.label,
                    fontWeight = OkWeight.Title,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
                fullRows(chosen, KEEP_PER_ROW).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { kid ->
                            KeepButton(kid.name, kid.key == keepKid?.key, Modifier.weight(1f).fillMaxHeight()) {
                                keep = kid.key
                                name = kid.name
                            }
                        }
                    }
                }
                val changes = preview != null && (preview.rulesChanged > 0 || preview.placesChanged > 0)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AppTheme.colors.soft)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        OkIcons.Sync,
                        contentDescription = null,
                        tint = if (changes) AppTheme.colors.destructive else AppTheme.colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        joinNote(preview),
                        style = OkType.small,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                Text(
                    str(R.string.p_name),
                    style = OkType.label,
                    fontWeight = OkWeight.Title,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
                CupertinoTextField(value = name, onValueChange = { name = it.take(NAME_MAX) }, placeholder = str(
                    R.string.p_the_childs_name,
                ))
            }
        }
        Spacer(Modifier.height(16.dp))
        OkButton(
            str(R.string.p_join_them),
            enabled = ready,
            onClick = { if (keepKid != null) onMerge(keepKid.phoneIds.first(), others, name.trim()) },
        )
    }
}

/** One of the joined children whose rules can be kept: white with an edge, filled blue when chosen. */
@Composable
private fun KeepButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(if (selected) AppTheme.colors.primary else AppTheme.colors.card)
            .border(1.dp, if (selected) AppTheme.colors.primary else AppTheme.colors.separator, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        val ink = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        Text(label, style = OkType.label, color = ink, textAlign = TextAlign.Center)
    }
}

private fun rulesCount(n: Int) = if (n == 1) str(R.string.pb_1_app_rule) else str(R.string.pb_x_app_rules, n)

private fun placesCount(n: Int) = if (n == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, n)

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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        ChoiceRow(
            str(R.string.p_a_new_child),
            str(R.string.p_quick_setup_is_on_their_rules_page),
            chosen == null,
            leading = { PlusMark() },
        ) { onPicked(null) }
        kids.forEach { kid ->
            ChoiceRow(
                str(R.string.p_another_device_for_x, kid.name),
                kid.describe(),
                chosen == kid.key,
                leading = { ChildFace(kid.name, kid.key, size = 40.dp) },
            ) { onPicked(kid.key) }
        }
    }
}

/** The "+" in front of "A new child". */
@Composable
private fun PlusMark() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(CircleShape).background(AppTheme.colors.soft)) {
        Icon(OkIcons.Plus, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(22.dp))
    }
}

private const val KEEP_PER_ROW = 3
private const val NAME_MAX = 60

/** Progress and outcome of a merge. With [donePage] the outcome is a page of its own, so "done" shows nothing here. */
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
        is MergeState.Done -> AppDialog(
            onDismiss = onDismiss,
            title = str(R.string.p_devices_joined),
            icon = Icons.Filled.CheckCircle,
            dismissText = str(R.string.p_done),
        ) {
            Text(
                str(R.string.p_x_now_shows_as_one_child_rules_you, state.name, state.name),
                style = MaterialTheme.typography.bodyMedium,
            )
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
