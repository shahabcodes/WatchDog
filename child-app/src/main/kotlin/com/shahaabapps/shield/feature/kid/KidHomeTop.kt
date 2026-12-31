package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.rules.clock
import kotlin.math.absoluteValue

// The top of the child's Home: their character on a sunny sky, then how long they can play.

private const val HOME_APPS = 8
private const val MORNING = 5
private const val NOON = 12
private const val EVENING = 17

/** "Good morning", "Good afternoon" or "Good evening" for [hour], with the child's name when there is one. */
internal fun kidGreeting(hour: Int, name: String): String {
    val part = when (hour) {
        in MORNING until NOON -> str(R.string.k_good_morning)
        in NOON until EVENING -> str(R.string.k_good_afternoon)
        else -> str(R.string.k_good_evening)
    }
    // Arabic has its own comma.
    val comma = if (AppText.locale().language == AppText.ARABIC) "،" else ","
    return if (name.isBlank()) part else "$part$comma ${name.trim()}"
}

/** The colour and character a child gets on this phone: always the same for the same child. */
internal fun kidColorOf(childId: String): ChildColor = ChildColor.at(childId.hashCode().absoluteValue % ChildColor.entries.size)

// From the eight a child has always started with, so a new character to pick never changes who they look like.
internal fun kidCharacterOf(childId: String): ChildCharacter =
    ChildCharacter.starters[childId.hashCode().absoluteValue % ChildCharacter.starters.size]

/** What the big line on Home says. [big] is null when there is no number to show; [wide] draws it smaller, for words. */
internal data class PlayTime(val headline: String, val big: String?, val sub: String?, val wide: Boolean = false)

/**
 * How long the child can still play today: what is left across the apps with a daily limit, and
 * under it when Bedtime starts ([bedtimeAt], a minute of the day, when that is soon). During a
 * rest time ([rest]) it names it and says until when instead; before today's numbers load it shows
 * a dash, never a made-up time.
 */
internal fun playTime(
    state: KidUiState,
    rest: KidRest?,
    bedtimeAt: Int? = null,
    nowMillis: Long = System.currentTimeMillis(),
): PlayTime {
    val limited = state.apps.filter { it.limitMinutes != null && !it.blocked }
    return when {
        rest != null -> restTime(rest)
        state.loading -> PlayTime(str(R.string.k_you_can_play_for), NOT_LOADED, null)
        limited.isEmpty() -> PlayTime(str(R.string.k_screen_time_today), formatDur(state.totalMinutes), str(
            R.string.k_no_daily_limits_on_your_apps,
        ))
        else -> {
            val left = limited.sumOf { minutesLeft(it, nowMillis) }
            val sub = when {
                left == 0 -> str(R.string.kv_all_used_for_today)
                bedtimeAt != null -> str(R.string.kv_bedtime_is_at_x, shortClock(bedtimeAt))
                else -> str(R.string.kv_left_today)
            }
            PlayTime(str(R.string.k_you_can_play_for), formatDur(left), sub)
        }
    }
}

/**
 * The minutes [app] can still be used: what is left of its limit, or the time a parent let it through
 * for where that runs longer. That time runs by the clock, so it is not added on top.
 */
internal fun minutesLeft(app: KidApp, nowMillis: Long): Int {
    val ofLimit = ((app.limitMinutes ?: 0) - app.minutes).coerceAtLeast(0)
    val letThrough = ((app.allowedUntilMillis - nowMillis + MINUTE_MILLIS - 1) / MINUTE_MILLIS).coerceAtLeast(0L).toInt()
    return maxOf(ofLimit, letThrough)
}

private const val MINUTE_MILLIS = 60_000L

/** A rest time that is on now: its name, "until 7 AM", and one true line about it. */
private fun restTime(rest: KidRest): PlayTime {
    val headline = when (rest.kind) {
        RestKind.CLOSED -> str(R.string.kv_apps_are_closed)
        RestKind.BEDTIME -> str(R.string.k_bedtime)
        RestKind.SCHOOL, RestKind.OWN_SCHOOL -> str(R.string.kw_school_time)
        RestKind.QUIET -> str(R.string.kv_quiet_time)
    }
    val sub = when (rest.kind) {
        RestKind.CLOSED, RestKind.BEDTIME -> str(R.string.kv_calls_still_work)
        RestKind.SCHOOL -> str(R.string.kv_time_saved_for_later)
        RestKind.OWN_SCHOOL, RestKind.QUIET -> str(R.string.kv_you_set_this_one)
    }
    return PlayTime(headline, str(R.string.kv_until_x, shortClock(rest.untilMinute)), sub, wide = true)
}

/** "9 PM" on the hour, "9:30 PM" otherwise. */
internal fun shortClock(minuteOfDay: Int): String = clock(minuteOfDay).replace(":00", "")

/** The apps shown on Home: those with a limit first, then the most used. */
internal fun homeApps(apps: List<KidApp>): List<KidApp> =
    apps.sortedWith(compareByDescending<KidApp> { it.limitMinutes != null }.thenByDescending { it.minutes }).take(HOME_APPS)

/**
 * The line under an app on Home and on My apps. An app whose time is used up says "All used" there,
 * and "Time is up" on its tile in the ask for more time ([inAskSheet]).
 */
internal fun homeAppLine(app: KidApp, nowMillis: Long, inAskSheet: Boolean = false): String {
    val limit = app.limitMinutes
    return when {
        // A rest time closes it whatever its own rule says: the tile says which.
        app.closedByRest != null -> restWord(app.closedByRest)
        app.allowedUntilMillis > nowMillis -> str(R.string.kc_x_left, formatDur(minutesLeft(app, nowMillis)))
        app.blocked -> str(R.string.k_closed)
        app.closedByHours -> str(R.string.kv_closed_now)
        limit == null -> str(R.string.k_open)
        app.minutes >= limit -> str(if (inAskSheet) R.string.k_time_is_up else R.string.ks_all_used)
        else -> str(R.string.kc_x_left, formatDur(limit - app.minutes))
    }
}

/** The one word for a rest time under an app it closes. */
private fun restWord(kind: RestKind): String = when (kind) {
    RestKind.CLOSED -> str(R.string.k_closed)
    RestKind.BEDTIME -> str(R.string.k_bedtime)
    RestKind.SCHOOL, RestKind.OWN_SCHOOL -> str(R.string.k_school)
    RestKind.QUIET -> str(R.string.kv_quiet_time)
}

/** Who the top of Home shows: the photo a parent chose, else the character the child picked. */
internal class KidLook(val childId: String, val character: ChildCharacter, val photo: ImageBitmap?)

/**
 * The child's character (or the photo a parent chose) on a sunny sky, under a greeting; a night sky
 * when [night]. Tapping the character changes it.
 */
@Composable
internal fun KidHero(greeting: String, look: KidLook, onChangePicture: () -> Unit, modifier: Modifier = Modifier, night: Boolean = false) {
    val childId = look.childId
    val photo = look.photo
    val ring1 = Color.White.copy(alpha = if (night) NIGHT_RING_1 else SUN_RING_1)
    val ring2 = Color.White.copy(alpha = if (night) NIGHT_RING_2 else SUN_RING_2)
    Box(
        modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT)
            .drawBehind {
                drawRect(skyBrush(night, size.height))
                val centre = Offset(size.width / 2, RING_CENTRE.toPx())
                drawCircle(ring1, RING_1.toPx(), centre)
                drawCircle(ring2, RING_2.toPx(), centre)
            },
    ) {
        Text(
            greeting,
            fontSize = 26.sp,
            lineHeight = 29.sp,
            fontWeight = OkWeight.Title,
            color = if (night) Color.White else SUN_INK,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 10.dp).semantics { heading() },
        )
        CompositionLocalProvider(
            LocalChildPhotos provides (photo?.let { mapOf(childId to it) } ?: emptyMap()),
            LocalChildCharacters provides mapOf(childId to look.character),
        ) {
            // The character stands behind the sheet's top edge; a photo sits clear of it.
            ChildFigure(
                childKey = childId,
                width = FIGURE_WIDTH,
                fade = false,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (photo != null) PHOTO_LIFT else 0.dp)
                    .clickable(role = Role.Button, onClickLabel = str(R.string.k_change_my_picture), onClick = onChangePicture)
                    .semantics { contentDescription = str(R.string.k_my_picture) },
            )
        }
    }
}

internal val HERO_HEIGHT = 404.dp
internal val SHEET_LIFT = 38.dp
private val FIGURE_WIDTH = 310.dp
private val PHOTO_LIFT = 76.dp
private val RING_CENTRE = 260.dp
private val RING_1 = 200.dp
private val RING_2 = 140.dp
private val SUN_INK = Color(0xFF14213D)
private val SUN_TOP = Color(0xFFFFDD73)
private val SUN_MID = Color(0xFFFFC23D)
private val SUN_END = Color(0xFFFFB92E)
private val NIGHT_TOP = Color(0xFF101B38)
private val NIGHT_MID = Color(0xFF23386F)
private val NIGHT_END = Color(0xFF3E5CB0)
private const val SUN_MID_AT = 0.7f
private const val NIGHT_MID_AT = 0.6f
private const val SKY_SLANT = 0.36f

/** The sky runs down and a little to the side, as the design's 160 degree gradient does. */
private fun skyBrush(night: Boolean, height: Float): Brush {
    val end = Offset(height * SKY_SLANT, height)
    return if (night) {
        Brush.linearGradient(0f to NIGHT_TOP, NIGHT_MID_AT to NIGHT_MID, 1f to NIGHT_END, start = Offset.Zero, end = end)
    } else {
        Brush.linearGradient(0f to SUN_TOP, SUN_MID_AT to SUN_MID, 1f to SUN_END, start = Offset.Zero, end = end)
    }
}
private const val SUN_RING_1 = 0.24f
private const val SUN_RING_2 = 0.28f
private const val NIGHT_RING_1 = 0.08f
private const val NIGHT_RING_2 = 0.1f

/** "You can play for" and the time left, centred. */
@Composable
internal fun PlayTimeBlock(time: PlayTime, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.fillMaxWidth()) {
        Text(
            time.headline,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
            color = kidColors.muted,
            textAlign = TextAlign.Center,
        )
        time.big?.let {
            val style = if (time.wide) OkType.bigNumber.copy(fontSize = 44.sp, lineHeight = 47.sp) else OkType.bigNumber
            // Tight spacing is for Latin digits and letters; with an Arabic unit ("15 د") it
            // makes the line measure too narrow, which broke it or cut the unit off.
            val spacing = if (it.all { c -> c.code < LATIN_END }) BIG_TIGHT else TextUnit.Unspecified
            Text(it, style = style, letterSpacing = spacing, color = kidColors.ink, textAlign = TextAlign.Center, softWrap = false)
        }
        time.sub?.let {
            Text(it, style = OkType.body, color = kidColors.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private val BIG_TIGHT = (-0.05).em
private const val LATIN_END = 0x250

/** Whether [app]'s time for today is used up (and no parent has let it through for now). */
internal fun homeAppTimeUp(app: KidApp, nowMillis: Long): Boolean {
    val limit = app.limitMinutes ?: return false
    return app.closedByRest == null && !app.blocked && !app.closedByHours && app.minutes >= limit &&
        app.allowedUntilMillis <= nowMillis
}

/** Whether [app] is closed right now: by a rest time, or closed by a parent or out of time and not let through for now. */
internal fun homeAppClosed(app: KidApp, nowMillis: Long): Boolean =
    app.closedByRest != null ||
        (app.allowedUntilMillis <= nowMillis && (app.blocked || app.closedByHours || homeAppTimeUp(app, nowMillis)))

/** "My apps" with a link to every rule, then up to eight apps and what is left of each. */
@Composable
internal fun HomeApps(apps: List<KidApp>, nowMillis: Long, onRules: () -> Unit, onApp: (KidApp) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
        KidLabel(str(R.string.k_my_apps), size = 20.sp) {
            Text(
                str(R.string.k_all_my_rules),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = kidColors.accent,
                modifier = Modifier
                    .clip(Shapes.card)
                    .clickable(role = Role.Button, onClick = onRules)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 2.dp, vertical = 14.dp),
            )
        }
        KidTileGrid(apps) { app, tile ->
            KidAppTile(
                label = app.label,
                iconBase64 = app.iconBase64,
                line = homeAppLine(app, nowMillis),
                modifier = tile,
                dim = homeAppClosed(app, nowMillis),
                onClick = { onApp(app) },
            )
        }
    }
}
