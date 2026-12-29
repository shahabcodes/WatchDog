package com.shahaabapps.watchdog.feature.quicksetup

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.daysSummary
import com.shahaabapps.watchdog.feature.home.PickButton
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.ui.AppLook

/**
 * Quick setup: four questions, already answered for the child's age, or the same
 * rules as a brother or sister. One button says what it will do. Nothing is
 * written until it is pressed, and everything can be changed later on Rules and
 * Apps.
 */
@Composable
fun QuickSetupSheet(
    childName: String,
    state: QuickState,
    /** The other children, whose rules can be copied. */
    siblings: List<ChildChoice>,
    onUse: (QuickAnswers) -> Unit,
    onCopy: (ChildChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    var age by rememberSaveable { mutableStateOf(AgeGroup.EIGHT_TO_TEN) }
    var sameAs by rememberSaveable { mutableStateOf("") }
    // The answers follow the age until one is changed by hand.
    var bedtime by rememberSaveable { mutableStateOf<Int?>(age.bedtimeStart) }
    var limit by rememberSaveable { mutableStateOf<Int?>(age.limitMinutes) }
    var ask by rememberSaveable { mutableStateOf(true) }
    var school by rememberSaveable { mutableStateOf(true) }
    val sibling = siblings.firstOrNull { it.id == sameAs }

    OkSheet(str(R.string.p_quick_setup_for_x, childName), onDismiss) {
        Text(
            str(R.string.p_four_answers_already_picked_for),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Question(OkIcons.Users, str(R.string.p_start_with)) {
                Choices(AgeGroup.entries.map { it.label }, AgeGroup.entries.indexOf(age).takeIf { sibling == null }, perRow = 2) {
                    age = AgeGroup.entries[it]
                    sameAs = ""
                    val picked = answersFor(age)
                    bedtime = picked.bedtimeStart
                    limit = picked.limitMinutes
                }
                siblings.forEach { other ->
                    SameAs(other, chosen = sibling?.id == other.id) { sameAs = other.id }
                }
            }
            if (sibling == null) {
                Question(OkIcons.Moon, str(R.string.p_when_is_bedtime)) {
                    val times = bedtimeChoices(age)
                    val labels = times.map { clock(it) } + str(R.string.p_no_bedtime)
                    Choices(labels, if (bedtime == null) times.size else times.indexOf(bedtime), perRow = 2) {
                        bedtime = times.getOrNull(it)
                    }
                }
                Question(OkIcons.Clock, str(R.string.p_how_long_a_day_for_each_video_and)) {
                    val labels = LIMIT_CHOICES.map {
                        when {
                            it < HOUR -> str(R.string.pa_x_min, it)
                            it == HOUR -> str(R.string.pa_t_1_hour)
                            else -> str(R.string.pa_x_hours, it / HOUR)
                        }
                    }
                    Choices(labels + str(
                        R.string.p_no_limit,
                    ), if (limit == null) LIMIT_CHOICES.size else LIMIT_CHOICES.indexOf(limit), perRow = 2) {
                        limit = LIMIT_CHOICES.getOrNull(it)
                    }
                    if (limit != null) Note(limitLine(state.playApps))
                }
                Question(OkIcons.Plus, str(R.string.p_when_x_installs_an_app, childName)) {
                    Choices(listOf(str(
                        R.string.p_ask_me_first,
                    ), str(R.string.p_let_it_open)), if (ask) 0 else 1, perRow = 2) { ask = it == 0 }
                    Note(
                        if (ask) {
                            str(R.string.p_it_stays_closed_until_you_have)
                        } else {
                            str(R.string.p_it_opens_with_screenshots_until)
                        },
                    )
                }
                Question(OkIcons.Sun, str(R.string.p_close_apps_during_school)) {
                    Choices(listOf(str(R.string.pa_yes), str(R.string.p_no)), if (school) 0 else 1, perRow = 2) { school = it == 0 }
                    if (school) Note(str(R.string.p_weekdays_8_am_to_3_pm_change_the, daysSummary(AppLook.schoolDays())))
                }
            } else {
                Note(
                    str(R.string.p_x_gets_x_s_app_rules_bedtime_and, childName, sibling.name, childName),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        if (sibling == null) {
            OkButton(str(R.string.p_use_these_answers), onClick = { onUse(QuickAnswers(bedtime, limit, ask, school)) })
        } else {
            OkButton(str(R.string.p_use_x_s_rules, sibling.name), onClick = { onCopy(sibling) })
        }
    }
}

/** One question: a tinted icon, the question, and its answers under it, on a soft card. */
@Composable
private fun Question(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AppTheme.colors.soft)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(22.dp))
            Text(
                title,
                style = OkType.label,
                fontWeight = OkWeight.Title,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 9.dp).semantics { heading() },
            )
        }
        content()
    }
}

/** Answers side by side in full rows; [chosen] is the index of the one picked, or null for none. */
@Composable
private fun Choices(labels: List<String>, chosen: Int?, perRow: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fullRows(labels.indices.toList(), perRow).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i ->
                    PickButton(labels[i], selected = i == chosen, onClick = { onPick(i) }, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

/** "Same as Emma": the other child's face and name; pale blue with a blue edge when chosen. */
@Composable
private fun SameAs(child: ChildChoice, chosen: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .then(if (chosen) Modifier.softShadow(3.dp, shape) else Modifier)
            .clip(shape)
            .background(if (chosen) AppTheme.colors.primary else AppTheme.colors.card)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box { ChildFace(child.name, child.key, size = 36.dp) }
        Text(
            str(R.string.p_same_as_x, child.name),
            style = OkType.label,
            color = if (chosen) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = OkType.small, color = AppTheme.colors.secondaryLabel)
}

/** The card on Rules that opens Quick setup, shown only while the child has no rules yet. */
@Composable
fun QuickSetupCard(childName: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AppTheme.colors.selected)
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(OkIcons.Tour, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(str(
                R.string.p_quick_setup,
            ), style = OkType.label, fontWeight = OkWeight.Title, color = MaterialTheme.colorScheme.onSurface)
            Text(
                str(R.string.p_four_questions_one_minute_first, childName),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
            )
        }
        Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(18.dp))
    }
}

private const val HOUR = 60
