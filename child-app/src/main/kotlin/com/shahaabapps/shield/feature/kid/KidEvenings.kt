package com.shahaabapps.shield.feature.kid

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.shield.DAYS_PER_WEEK
import com.shahaabapps.shield.MILLIS_PER_HOUR
import com.shahaabapps.shield.MILLIS_PER_MINUTE
import com.shahaabapps.shield.MINUTES_PER_DAY
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ChildZone
import com.shahaabapps.shield.enforcement.EnforcementPermissions
import com.shahaabapps.shield.enforcement.FocusExempt
import com.shahaabapps.shield.enforcement.TrustedClock
import com.shahaabapps.shield.enforcement.UsageTracker
import com.shahaabapps.shield.ui.isAppDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/** One evening's Bedtime, from when it began to when it ended, in epoch millis. */
internal data class BedEvening(val start: Long, val end: Long)

/**
 * "Evenings in a row, ready for bed on time": a count worked out on this phone, from what the
 * phone itself recorded, every time Home is opened. Nothing is stored and nothing is sent.
 *
 * An evening counts when Bedtime was on that evening and, from the minute it began until it
 * ended, the apps Bedtime closes were in front for less than [USED_MS] in all. The home screen,
 * calls, the keyboard, Okiddo Kids and the apps a parent keeps open at Bedtime do not count
 * against it. The count runs back from the last finished Bedtime and stops at the first evening
 * that was not on time, or that the phone no longer has a record of. It only reads; it changes
 * no rule.
 */
internal object KidEvenings {
    /** As many stars as the strip has. */
    const val STARS = DAYS_PER_WEEK

    /** Days looked back for [STARS] evenings (Bedtime can be off on some days). */
    private const val LOOK_BACK_DAYS = 9L

    /** Less than this of other apps during Bedtime is still "on time" (a closed app flashes before its closed screen). */
    const val USED_MS = 2 * MILLIS_PER_MINUTE

    /** Events from this long before an evening tell which app was open when it began. */
    const val OPEN_BEFORE_MS = 6 * MILLIS_PER_HOUR

    /**
     * The last [count] evenings Bedtime ran and has ended, newest first. An evening is a day the
     * window is on for, from its start; after midnight it only goes on where the next day has
     * Bedtime too, as the phone itself applies it.
     */
    fun evenings(bed: FocusWindow, now: ZonedDateTime, count: Int = STARS): List<BedEvening> {
        val length = (bed.endMinute - bed.startMinute + MINUTES_PER_DAY) % MINUTES_PER_DAY
        if (!bed.enabled || length == 0) return emptyList()
        val nowMillis = now.toInstant().toEpochMilli()
        return (0..LOOK_BACK_DAYS).mapNotNull { back ->
            val day = now.toLocalDate().minusDays(back)
            if (day.dayOfWeek.value !in bed.days) return@mapNotNull null
            val start = day.atStartOfDay(now.zone).plusMinutes(bed.startMinute.toLong())
            val midnight = day.plusDays(1).atStartOfDay(now.zone)
            val whole = start.plusMinutes(length.toLong())
            val end = if (whole.isAfter(midnight) && day.plusDays(1).dayOfWeek.value !in bed.days) midnight else whole
            BedEvening(start.toInstant().toEpochMilli(), end.toInstant().toEpochMilli()).takeIf { it.end <= nowMillis }
        }.take(count)
    }

    /** Whether the apps outside [allowed] were in front for less than [USED_MS] during [evening]. [events] are in time order. */
    fun onTime(evening: BedEvening, events: List<UsageTracker.AppEvent>, allowed: Set<String>): Boolean {
        val around = events.filter { it.timeStamp >= evening.start - OPEN_BEFORE_MS && it.timeStamp < evening.end }
        val used = UsageTracker.millisByPackage(around, evening.start, evening.end)
        return used.filterKeys { it !in allowed }.values.sum() < USED_MS
    }

    /**
     * How many of [evenings] (newest first) were on time, one after the other. Evenings that began
     * before [knownFrom], the oldest thing the phone still remembers, are not known and end the
     * count. Null when not even the newest evening is known: then there is nothing to say.
     */
    fun inARow(evenings: List<BedEvening>, events: List<UsageTracker.AppEvent>, allowed: Set<String>, knownFrom: Long): Int? {
        val known = evenings.takeWhile { it.start >= knownFrom }
        if (known.isEmpty()) return null
        return known.takeWhile { onTime(it, events, allowed) }.size
    }

    /**
     * The count for this phone now, or null when there is none to show: Bedtime is off, the phone
     * may not read app use, or it has no record reaching back to the last Bedtime.
     */
    fun read(context: Context, bed: FocusWindow): Int? {
        if (!bed.enabled || !EnforcementPermissions.hasUsageAccess(context)) return null
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        // Bedtime runs on the trusted clock in the child's zone; the phone stamps app use with its own clock.
        val phoneNow = System.currentTimeMillis()
        val ahead = phoneNow - TrustedClock.now()
        val evenings = evenings(bed, ChildZone.now()).map { BedEvening(it.start + ahead, it.end + ahead) }
        if (evenings.isEmpty()) return null
        val log = runCatching { readEvents(manager, evenings.last().start - OPEN_BEFORE_MS, phoneNow) }.getOrNull() ?: return null
        val knownFrom = log.first ?: return null
        val allowed = FocusExempt.compute(context) + context.packageName + bed.allowedPackages
        return inARow(evenings, log.second, allowed, knownFrom)
    }

    /** The time of the oldest event the phone still has since [from], and the open and close events since then. */
    private fun readEvents(manager: UsageStatsManager, from: Long, to: Long): Pair<Long?, List<UsageTracker.AppEvent>> {
        val events = manager.queryEvents(from, to) ?: return null to emptyList()
        val list = ArrayList<UsageTracker.AppEvent>()
        var oldest: Long? = null
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (oldest == null) oldest = e.timeStamp
            if (e.eventType in COUNTED) list += UsageTracker.AppEvent(e.eventType, e.packageName, e.className, e.timeStamp)
        }
        return oldest to list
    }

    /** The events [UsageTracker.millisByPackage] reads; the rest are skipped to keep the list short. */
    private val COUNTED = setOf(
        UsageTracker.EVENT_RESUMED,
        UsageTracker.EVENT_PAUSED,
        UsageTracker.EVENT_SCREEN_OFF,
        UsageTracker.EVENT_STOPPED,
        UsageTracker.EVENT_SHUTDOWN,
        UsageTracker.EVENT_STARTUP,
    )
}

/** The words under the stars for [count] evenings in a row. */
internal fun eveningsLine(count: Int): String = when (count) {
    0 -> str(R.string.kf_no_evenings_in_a_row_yet)
    1 -> str(R.string.kf_one_evening_ready_for_bed_on_time)
    else -> str(R.string.kf_x_evenings_in_a_row_ready_for_bed, count.toString())
}

/**
 * The strip at the end of Home: seven stars, one lit for each evening in a row the child was
 * ready for bed on time. Nothing is drawn until the count is known, or when there is none
 * (Bedtime off, or no record on the phone).
 */
@Composable
internal fun KidEveningsStrip(bedtime: FocusWindow, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val count by produceState<Int?>(initialValue = null, bedtime) {
        value = withContext(Dispatchers.IO) { runCatching { KidEvenings.read(context, bedtime) }.getOrNull() }
    }
    val lit = count ?: return
    val line = eveningsLine(lit)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (isAppDark) STRIP_DARK else STRIP_LIGHT)
            .padding(16.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(bottom = 8.dp).clearAndSetSemantics {}) {
            repeat(KidEvenings.STARS) { i ->
                Icon(OkIcons.Star, contentDescription = null, tint = if (i < lit) STAR_ON else STAR_OFF, modifier = Modifier.size(28.dp))
            }
        }
        Text(line, color = kidColors.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = OkWeight.Title, textAlign = TextAlign.Center)
        Text(
            str(if (lit == 0) R.string.kf_one_star_for_each_evening else R.string.kf_one_star_for_each),
            color = kidColors.muted,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private val STRIP_LIGHT = Color(0xFFFFF6DE)
private val STRIP_DARK = Color(0xFF2E2D3C)
private val STAR_ON = Color(0xFFF0A000)
private val STAR_OFF = Color(0xFF8A95AB)
