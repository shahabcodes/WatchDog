package com.shahaabapps.watchdog.feature.quicksetup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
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
            Question(OkIcons.Users, ChildColor.CORAL, str(R.string.p_start_with)) {
                Choices(AgeGroup.entries.map { it.label }, AgeGroup.entries.indexOf(age).takeIf { sibling == null }, perRow = 2) {
                    age = AgeGroup.entries[it]
                    sameAs = ""
                    val picked = answersFor(age)
                    bedtime = picked.bedtimeStart
                    limit = picked.limitMinutes
                }
                fullRows(siblings, SAME_AS_PER_ROW).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEach { other ->
                            SameAs(other, chosen = sibling?.id == other.id, Modifier.weight(1f).fillMaxHeight()) { sameAs = other.id }
                        }
                    }
                }
            }
            if (sibling == null) {
                Question(OkIcons.Moon, ChildColor.VIOLET, str(R.string.p_when_is_bedtime)) {
                    val times = bedtimeChoices(age)
                    val labels = times.map { clock(it) } + str(R.string.p_no_bedtime)
                    Choices(labels, if (bedtime == null) times.size else times.indexOf(bedtime), perRow = 2) {
                        bedtime = times.getOrNull(it)
                    }
                }
                Question(OkIcons.Clock, ChildColor.BLUE, str(R.string.p_how_long_a_day_for_each_video_and)) {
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
                Question(OkIcons.Plus, ChildColor.BLUE, str(R.string.p_when_x_installs_an_app, childName)) {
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
                Question(OkIcons.Sun, ChildColor.YELLOW, str(R.string.p_close_apps_during_school)) {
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
            OkButton(str(R.string.px_use_the_same_rules_as_x, sibling.name), onClick = { onCopy(sibling) })
        }
    }
}

/** One question: a tinted icon, the question, and its answers under it, on a soft card. */
@Composable
private fun Question(icon: ImageVector, color: ChildColor, title: String, content: @Composable () -> Unit) {
    val dark = AppTheme.colors.dark
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(AppTheme.colors.soft)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(color.from(dark)),
            ) {
                Icon(icon, contentDescription = null, tint = color.ink(dark), modifier = Modifier.size(22.dp))
            }
            Text(
                title,
                style = OkType.sheetTitle.copy(fontSize = 17.5.sp, lineHeight = 22.sp, letterSpacing = (-0.028).em),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 10.dp).semantics { heading() },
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

/** "Same as Emma": the other child's face over the words, on a tile; pale blue with a blue edge when chosen. */
@Composable
private fun SameAs(child: ChildChoice, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(if (chosen) AppTheme.colors.selected else AppTheme.colors.card)
            .then(if (chosen) Modifier.border(3.dp, AppTheme.colors.primary, shape) else Modifier)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(start = 4.dp, end = 4.dp, top = 11.dp, bottom = 10.dp),
    ) {
        ChildFace(child.name, child.key, size = 44.dp)
        Text(
            str(R.string.p_same_as_x, child.name),
            style = OkType.label.copy(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 5.dp),
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = OkType.body.copy(fontSize = 15.sp, lineHeight = 20.sp), color = AppTheme.colors.secondaryLabel)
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
private const val SAME_AS_PER_ROW = 3
