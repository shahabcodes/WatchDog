package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.PageLine
import com.shahaabapps.watchdog.ui.shell.PageTitle
import com.shahaabapps.watchdog.ui.shell.PinnedPage

/** What a child's devices are today, under their name: "Pixel 7a now", "2 devices now". */
internal fun KidView.describe(): String =
    if (merged) str(R.string.p_x_devices_now, phones.size) else str(R.string.pb_x_now, phoneLabel(phones.first(), phones))

/** The heading of the join page: "Do both belong to Leo?" for two, "Do they all belong to Leo?" for more. */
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

private fun rulesCount(n: Int) = if (n == 1) str(R.string.pb_1_app_rule) else str(R.string.pb_x_app_rules, n)

private fun placesCount(n: Int) = if (n == 1) str(R.string.pb_1_place) else str(R.string.pb_x_places, n)

/** What a child is called where their devices are told apart: the device's own name, or how many they have. */
private fun KidView.deviceName(): String =
    if (merged) str(R.string.family_x_devices, phones.size) else phoneLabel(phones.first(), phones)

/** The words on the "Keep the rules from" buttons: the devices' names, or the children's where two devices share a name. */
internal fun keepNames(chosen: List<Pair<String, String>>): List<String> {
    val devices = chosen.map { it.second }
    return if (devices.distinct().size == devices.size) devices else chosen.map { it.first }
}

/** What the page does: counting what would change, joining, and leaving. */
internal class JoinActions(
    val onPreview: (keepFrom: String, others: List<String>) -> Unit,
    val onMerge: (keepFrom: String, others: List<String>, name: String) -> Unit,
    val onBack: () -> Unit,
)

/**
 * Joining a device that is already linked to the child it belongs to ([opened], one of [kids]). The
 * parent picks the other child by hand, then whose rules to keep and the name. [preview] counts what the
 * others lose (null while counting).
 */
@Composable
internal fun JoinPage(kids: List<KidView>, opened: KidView, preview: MergePreview?, actions: JoinActions) {
    var picked by remember { mutableStateOf(setOf(opened.key)) }
    var keep by remember { mutableStateOf(opened.key) }
    var name by remember { mutableStateOf(opened.name) }
    val chosen = kids.filter { it.key in picked }
    val keepKid = chosen.firstOrNull { it.key == keep } ?: chosen.firstOrNull()
    val ready = chosen.size >= 2 && keepKid != null && name.isNotBlank()
    val others = chosen.filter { it.key != keepKid?.key }.flatMap { it.phoneIds }
    LaunchedEffect(keepKid?.key, others) {
        if (keepKid != null && others.isNotEmpty()) actions.onPreview(keepKid.phoneIds.first(), others)
    }
    HideMenu()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_devices), onBack = actions.onBack)
        PinnedPage(
            bottom = {
                OkButton(
                    str(R.string.p_join_them),
                    enabled = ready,
                    onClick = { if (keepKid != null) actions.onMerge(keepKid.phoneIds.first(), others, name.trim()) },
                )
            },
        ) {
            JoinStage(opened, chosen.firstOrNull { it.key != opened.key })
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PageTitle(joinTitle(chosen.size, name.trim()))
                PageLine(str(R.string.qu_join_them_and_they_show_as_one))
            }
            JoinList(kids.filter { it.key != opened.key }, picked) { key ->
                picked = if (key in picked) picked - key else picked + key
                // The rules kept are always one of the children being joined.
                if (keep !in picked) keep = opened.key
            }
            if (keepKid != null && chosen.size >= 2) {
                KeepChoice(chosen, keepKid.key) { kid ->
                    keep = kid.key
                    name = kid.name
                }
                JoinNote(preview)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    JoinHeading(str(R.string.p_name))
                    CupertinoTextField(
                        value = name,
                        onValueChange = { name = it.take(NAME_MAX) },
                        placeholder = str(R.string.p_the_childs_name),
                    )
                }
            }
        }
    }
}

/** The opened child's device and the picked one, with the child between them. */
@Composable
private fun JoinStage(opened: KidView, other: KidView?) {
    DeviceStageCard(opened.key) {
        StageRow {
            KidTile(opened, Modifier.weight(1f).fillMaxHeight())
            StageFace(opened.name, opened.key)
            if (other != null) KidTile(other, Modifier.weight(1f).fillMaxHeight()) else StageGap(Modifier.weight(1f))
        }
    }
}

@Composable
private fun KidTile(kid: KidView, modifier: Modifier = Modifier) {
    val label = kid.deviceName()
    val kind = if (kid.merged) null else kindOf(kid.phones.first())
    StageTile(label, deviceUnderline(label, kind, unknown = kid.name), kind, modifier)
}

/** The other children, each with a tick box: the parent says which of them is really this child. */
@Composable
private fun JoinList(kids: List<KidView>, picked: Set<String>, onToggle: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(Shapes.listCard).background(AppTheme.colors.card).padding(8.dp)) {
        kids.forEach { kid ->
            ChoiceRow(
                kid.name,
                kid.describe(),
                kid.key in picked,
                multi = true,
                leading = { ChildFace(kid.name, kid.key, size = 42.dp) },
            ) { onToggle(kid.key) }
        }
    }
}

@Composable
private fun KeepChoice(chosen: List<KidView>, keep: String, onKeep: (KidView) -> Unit) {
    val names = keepNames(chosen.map { it.name to it.deviceName() })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        JoinHeading(str(R.string.p_keep_the_rules_from))
        fullRows(chosen.zip(names), KEEP_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (kid, label) ->
                    KeepButton(label, kid.key == keep, Modifier.weight(1f).fillMaxHeight()) { onKeep(kid) }
                }
            }
        }
    }
}

@Composable
private fun JoinHeading(text: String) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 18.sp, lineHeight = 23.sp),
        fontWeight = OkWeight.Title,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}

/** What joining replaces, on a pale card. The mark is red when something is replaced. */
@Composable
private fun JoinNote(preview: MergePreview?) {
    val changes = preview != null && (preview.rulesChanged > 0 || preview.placesChanged > 0)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(
            OkIcons.Sync,
            contentDescription = null,
            tint = if (changes) AppTheme.colors.destructive else AppTheme.colors.accent,
            modifier = Modifier.size(24.dp),
        )
        Text(joinNote(preview), style = OkType.small, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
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

private const val KEEP_PER_ROW = 3
private const val NAME_MAX = 60
