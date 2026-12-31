package com.shahaabapps.watchdog.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.DevicePermissions
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.overview.relativeTime
import com.shahaabapps.watchdog.ui.shell.deviceOnline
import kotlinx.coroutines.delay

/**
 * Whether a child's device answers, and when somebody last used it. [seenMillis] is its last check-in
 * (every 2 minutes); [usedMillis] the last moment it was unlocked with an app in front, null when it has
 * not said (an older Okiddo Kids). [inHand]: it was in use when it last reported.
 */
data class Presence(val seenMillis: Long, val usedMillis: Long? = null, val inHand: Boolean = false) {

    fun online(now: Long): Boolean = deviceOnline(seenMillis, now)

    /** In use at its last report, and still answering. */
    fun inUse(now: Long): Boolean = inHand && online(now)

    companion object {
        fun of(seenMillis: Long, said: DevicePermissions?): Presence? {
            if (seenMillis <= 0) return null
            val used = said?.lastUsedMillis
            // A device in use gives the moment of the report itself.
            return Presence(seenMillis, used, inHand = used != null && said.reportedAtMillis in 1..used)
        }

        /** One answer for a child's devices; null when none was ever seen. */
        fun of(devices: List<Presence>): Presence? {
            if (devices.isEmpty()) return null
            // The device in someone's hands speaks for the child, with its own two times.
            return devices.filter { it.inHand }.maxByOrNull { it.seenMillis }
                ?.takeIf { hand -> devices.all { it.seenMillis - hand.seenMillis < CHECK_IN_SPREAD_MS } }
                ?: Presence(devices.maxOf { it.seenMillis }, devices.mapNotNull { it.usedMillis }.maxOrNull())
        }

        /** Two devices that both answer checked in at most this far apart. */
        private const val CHECK_IN_SPREAD_MS = 5 * MINUTE_MS
    }
}

/**
 * "Online, in use now", "Online, last used 12 min ago", "Offline, last seen 2 h ago". [short] leaves out
 * "Online" where the green dot says it: "In use now", "Used 12 min ago".
 */
internal fun presenceText(presence: Presence, now: Long, short: Boolean = false): String {
    val used = presence.usedMillis
    return when {
        !presence.online(now) ->
            str(if (short) R.string.pn_offline_x else R.string.pn_offline_last_seen_x, relativeTime(presence.seenMillis, now))
        presence.inUse(now) -> str(if (short) R.string.pn_in_use_now else R.string.pn_online_in_use_now)
        used == null -> str(R.string.p_online)
        else -> str(if (short) R.string.pn_used_x else R.string.pn_online_last_used_x, relativeTime(used, now))
    }
}

/** The time, looked at again every half minute, so "online" turns to "offline" when a phone stops answering. */
@Composable
internal fun rememberPresenceClock(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(CLOCK_MS)
            value = System.currentTimeMillis()
        }
    }
    return now
}

/** The line itself: a green dot while the device answers, a grey one while it does not, and the words. */
@Composable
internal fun PresenceLine(online: Boolean, text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, lines: Int = 1) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.padding(top = 1.dp).size(8.dp).clip(CircleShape).background(if (online) ONLINE else OFFLINE))
        Text(text, style = style, color = color, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
}

private const val CLOCK_MS = 30_000L
private val ONLINE = Color(0xFF1FA463)
private val OFFLINE = Color(0xFF8A94A8)
