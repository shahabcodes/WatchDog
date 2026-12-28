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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.feature.dashboard.MergeState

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
    if (merged) "${phones.size} devices now" else "${phoneLabel(phones.first(), phones)} now"

/** The heading of the join sheet: "Do both belong to Leo?" for two, "Do they all belong to Leo?" for more. */
internal fun joinTitle(chosen: Int, name: String): String = when {
    chosen < 2 -> "Join devices"
    name.isBlank() -> if (chosen == 2) "Do both belong to one child?" else "Do they all belong to one child?"
    chosen == 2 -> "Do both belong to $name?"
    else -> "Do they all belong to $name?"
}

/** What joining replaces on the other devices; null [preview] is still being counted. */
internal fun joinNote(preview: MergePreview?): String = when {
    preview == null -> "Checking what changes…"
    preview.rulesChanged == 0 && preview.placesChanged == 0 -> "The other devices' rules and places stay as they are."
    else -> "On the other devices, ${count(preview.rulesChanged, "app rule")} and ${count(preview.placesChanged, "place")} " +
        "are replaced. Bedtime, school and app installs are copied too."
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
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Join them and they show as one child, with one set of rules. Each device counts its own time.",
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
                    "Keep the rules from",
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
                    "Name",
                    style = OkType.label,
                    fontWeight = OkWeight.Title,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
                CupertinoTextField(value = name, onValueChange = { name = it.take(NAME_MAX) }, placeholder = "The child's name")
            }
        }
        Spacer(Modifier.height(16.dp))
        OkButton(
            "Join them",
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

private fun count(n: Int, what: String) = if (n == 1) "1 $what" else "$n ${what}s"

/** After pairing: is the new device a new child, or another device of one already here? */
@Composable
fun AnotherPhoneDialog(
    kids: List<KidView>,
    onPick: (KidView) -> Unit,
    onNewChild: () -> Unit,
) {
    var picked by remember { mutableStateOf<String?>(null) }
    // Closing the sheet without choosing leaves it as a new child, as "A new child" does.
    OkSheet("Whose device is this?", onNewChild) {
        Text(
            "It is linked. Another device of a child you already have gets the same rules.",
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChoiceRow("A new child", "It shows as its own child", picked == null, leading = { PlusMark() }) { picked = null }
            kids.forEach { kid ->
                ChoiceRow(
                    "Another device for ${kid.name}",
                    kid.describe(),
                    picked == kid.key,
                    leading = { ChildFace(kid.name, kid.key, size = 40.dp) },
                ) { picked = kid.key }
            }
        }
        Spacer(Modifier.height(16.dp))
        OkButton(
            "Continue",
            onClick = {
                val kid = kids.firstOrNull { it.key == picked }
                if (kid != null) onPick(kid) else onNewChild()
            },
        )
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

/** Progress and outcome of a merge. */
@Composable
fun MergeStateDialog(state: MergeState, onDismiss: () -> Unit) {
    when (state) {
        MergeState.Working -> AppDialog(
            onDismiss = { },
            title = "Joining…",
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppLoader(size = 22.dp)
                Text("  Copying the rules to every device.")
            }
        }
        is MergeState.Done -> AppDialog(
            onDismiss = onDismiss,
            title = "Devices joined",
            icon = Icons.Filled.CheckCircle,
            dismissText = "Done",
        ) {
            Text(
                "${state.name} now shows as one child. Rules you set reach every device, and each device counts its own time. " +
                    "Pick the device at the top of ${state.name}'s page.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        is MergeState.Error -> AppDialog(
            onDismiss = onDismiss,
            title = "Couldn't join them",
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
            if (online) "  · Online" else "  · Offline",
            style = MaterialTheme.typography.bodySmall,
            color = if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel,
        )
    }
}
