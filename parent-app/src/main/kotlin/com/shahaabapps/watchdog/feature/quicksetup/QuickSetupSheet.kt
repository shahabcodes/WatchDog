package com.shahaabapps.watchdog.feature.quicksetup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.FocusSettings
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.RulesSubPage
import com.shahaabapps.watchdog.feature.focus.daysSummary
import com.shahaabapps.watchdog.feature.home.PickButton
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.ui.AppLook
import com.shahaabapps.watchdog.ui.shell.HideMenu
import com.shahaabapps.watchdog.ui.shell.LocalCurrentKidKey

/**
 * Quick setup, as a page of its own over Rules (back arrow, no Menu button):
 * the child, four questions already answered for an age group, or the same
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
    // The child's age in whole years when a date of birth is stored: one "Age 14" tile, as the design has it.
    // The stored date of birth is not used to choose the rules: the child's own phone can set it.
    val years: Int? = null
    var age by rememberSaveable { mutableStateOf(years?.let(::ageGroupFor) ?: AgeGroup.EIGHT_TO_TEN) }
    var sameAs by rememberSaveable { mutableStateOf("") }
    // The answers follow the age until one is changed by hand.
    var bedtime by rememberSaveable { mutableStateOf<Int?>(age.bedtimeStart) }
    var limit by rememberSaveable { mutableStateOf<Int?>(age.limitMinutes) }
    var ask by rememberSaveable { mutableStateOf(true) }
    var school by rememberSaveable { mutableStateOf(true) }
    val sibling = siblings.firstOrNull { it.id == sameAs }

    HideMenu()
    // The page covers Rules: nothing under it is touched through it.
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        RulesSubPage(title = str(R.string.p_quick_setup), onBack = onDismiss) {
            PageHead(childName)
            StartWith(
                age = age.takeIf { sibling == null },
                years = years,
                siblings = siblings,
                sameAs = sibling?.id,
                onAge = {
                    age = it
                    sameAs = ""
                    val picked = answersFor(it)
                    bedtime = picked.bedtimeStart
                    limit = picked.limitMinutes
                },
                onSameAs = { sameAs = it },
            )
            if (sibling == null) {
                Question(OkIcons.Moon, ChildColor.VIOLET, str(R.string.p_when_is_bedtime)) {
                    val times = bedtimeChoices(age)
                    val labels = times.map { clock(it) } + str(R.string.p_no_bedtime)
                    Choices(labels, if (bedtime == null) times.size else times.indexOf(bedtime)) { bedtime = times.getOrNull(it) }
                }
                Question(OkIcons.Clock, ChildColor.BLUE, str(R.string.p_how_long_a_day_for_each_video_and)) {
                    val labels = LIMIT_CHOICES.map {
                        when {
                            it < HOUR -> str(R.string.pa_x_min, it)
                            it == HOUR -> str(R.string.pa_t_1_hour)
                            else -> str(R.string.pa_x_hours, it / HOUR)
                        }
                    } + str(R.string.p_no_limit)
                    Choices(labels, if (limit == null) LIMIT_CHOICES.size else LIMIT_CHOICES.indexOf(limit)) {
                        limit = LIMIT_CHOICES.getOrNull(it)
                    }
                    if (limit != null) Note(limitLine(state.playApps))
                }
                Question(OkIcons.Plus, ChildColor.BLUE, str(R.string.p_when_x_installs_an_app, childName)) {
                    Choices(listOf(str(R.string.p_ask_me_first), str(R.string.p_let_it_open)), if (ask) 0 else 1) { ask = it == 0 }
                    Note(if (ask) str(R.string.p_it_stays_closed_until_you_have) else str(R.string.p_it_opens_with_screenshots_until))
                }
                Question(OkIcons.School, ChildColor.YELLOW, str(R.string.p_close_apps_during_school)) {
                    Choices(listOf(str(R.string.pa_yes), str(R.string.p_no)), if (school) 0 else 1) { school = it == 0 }
                    if (school) Note(str(R.string.p_weekdays_8_am_to_3_pm_change_the, daysSummary(AppLook.schoolDays())))
                }
                OkButton(str(R.string.p_use_these_answers), onClick = { onUse(QuickAnswers(bedtime, limit, ask, school)) })
            } else {
                Question(OkIcons.Check, ChildColor.GREEN, str(R.string.py_what_x_gets, childName)) {
                    val lines = copyLines(sibling.id, state.rules)
                    // Until the other child's rules are read, the same in one sentence: no count is shown before it is known.
                    if (lines == null) {
                        Note(str(R.string.p_x_gets_x_s_app_rules_bedtime_and, childName, sibling.name, childName))
                    } else {
                        GetsList(lines)
                    }
                }
                OkButton(str(R.string.px_use_the_same_rules_as_x, sibling.name), onClick = { onCopy(sibling) })
            }
        }
    }
}

/**
 * The lines of "What Omar gets" for a copy from [sourceId], from the rules and
 * times the button would write. Null until they are read, or when they can't be.
 */
@Composable
private fun copyLines(sourceId: String, has: List<AppRule>, vm: QuickSetupViewModel = hiltViewModel()): List<GetsLine>? {
    val source by produceState<Pair<List<AppRule>, FocusSettings>?>(null, sourceId) {
        value = null
        vm.copySource(sourceId).collect { value = it }
    }
    return source?.let { (rules, focus) -> copyGets(rulesToCopy(rules, has, nowMillis = 0L), focusToCopy(focus)) }
}

/** The facts one under another, each after a small green dot. */
@Composable
private fun GetsList(lines: List<GetsLine>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
    ) {
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 8.dp).size(9.dp).clip(CircleShape).background(GETS_DOT))
                Text(
                    getsWords(line),
                    style = OkType.body.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** The child's face, then "Four answers for Omar" and that anything can be changed later. */
@Composable
private fun PageHead(childName: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
        ChildFace(childName, LocalCurrentKidKey.current, size = 84.dp)
        Column(Modifier.weight(1f)) {
            Text(
                str(R.string.py_four_answers_for_x, childName),
                style = OkType.headline,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.p_four_answers_already_picked_for),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The child's age in whole years, where a date of birth is stored for them; null when none is. */
val LocalChildAge = staticCompositionLocalOf<Int?> { null }

/**
 * "Start with": the child's age, or the same rules as a brother or sister, as
 * tiles three to a row. With a date of birth stored there is the one tile
 * "Age 14", as the design shows; without one ([years] null) the four groups
 * are offered.
 */
@Composable
private fun StartWith(
    age: AgeGroup?,
    years: Int?,
    siblings: List<ChildChoice>,
    sameAs: String?,
    onAge: (AgeGroup) -> Unit,
    onSameAs: (String) -> Unit,
) {
    Question(OkIcons.Users, ChildColor.CORAL, str(R.string.p_start_with)) {
        val own = years?.let(::ageGroupFor)
        val tiles: List<Any> = (own?.let(::listOf) ?: AgeGroup.entries) + siblings
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            fullRows(tiles, START_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { tile ->
                        val at = Modifier.weight(1f).fillMaxHeight()
                        if (tile is AgeGroup) {
                            val label = if (years != null) str(R.string.pr5_age_x, years) else tile.label
                            StartTile(label, tile == age, at, onClick = { onAge(tile) }) { AgeMark() }
                        } else if (tile is ChildChoice) {
                            val label = str(R.string.p_same_as_x, tile.name)
                            StartTile(label, tile.id == sameAs, at, onClick = { onSameAs(tile.id) }) {
                                ChildFace(tile.name, tile.key, size = 44.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The mark of an age group: a star on a dark round ground. */
@Composable
private fun AgeMark() {
    val fill = if (AppTheme.colors.dark) AGE_FILL_DARK else AGE_FILL
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(CircleShape).background(fill)) {
        Icon(OkIcons.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
    }
}

/** One question: a tinted icon, the question, and its answers under it, on a card. */
@Composable
private fun Question(icon: ImageVector, color: ChildColor, title: String, content: @Composable () -> Unit) {
    val dark = AppTheme.colors.dark
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(AppTheme.colors.card)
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
                modifier = Modifier.padding(start = 10.dp).weight(1f).semantics { heading() },
            )
        }
        content()
    }
}

/** Answers side by side in one even row; [chosen] is the index of the one picked. */
@Composable
private fun Choices(labels: List<String>, chosen: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.indices.chunked(if (labels.size > EVEN_ROW_MAX) 2 else labels.size).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i ->
                    PickButton(labels[i], selected = i == chosen, onClick = { onPick(i) }, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

/** A tile of "Start with": a mark over its words, soft grey; pale blue with a blue edge when chosen. */
@Composable
private fun StartTile(label: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit, mark: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(if (chosen) AppTheme.colors.selected else AppTheme.colors.soft)
            .then(if (chosen) Modifier.border(3.dp, AppTheme.colors.primary, shape) else Modifier)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(start = 4.dp, end = 4.dp, top = 11.dp, bottom = 10.dp),
    ) {
        mark()
        Text(
            label,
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
private const val START_PER_ROW = 3
private const val EVEN_ROW_MAX = 4
private val GETS_DOT = Color(0xFF1FAF73)
private val AGE_FILL = Color(0xFF14213D)
private val AGE_FILL_DARK = Color(0xFF2F56B8)
