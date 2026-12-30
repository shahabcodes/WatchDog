package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.geofence.arrivalLine
import com.shahaabapps.watchdog.feature.home.isHomePlace
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.messaging.homeMessageText

/**
 * One card of the family's history rows (places, answered asks, blocked attempts), divided
 * by hairlines. Each row is about one child: their name is in its words, and with [several]
 * children it stands under the rows whose words don't say it. Rows about an app lead with it
 * and show its icon ([icons]: package to Base64 PNG), and open that app's rule page when
 * tapped ([onOpenApp], by the phone the row came from). An arrival or a leaving opens the Map's
 * replay of that day at that minute ([onOpenPlace]); the other rows lead nowhere.
 */
@Composable
internal fun FeedCard(
    rows: List<FamilyRow>,
    icons: Map<String, String>,
    /** The family has more than one child, so every row says whose it is. */
    several: Boolean,
    onOpenApp: (phoneId: String, appPackage: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlace: (phoneId: String, atMillis: Long) -> Unit = { _, _ -> },
) {
    // Flat, as every list card of the design: white on the pale page, no edge.
    Surface(shape = RoundedCornerShape(26.dp), color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        Column {
            rows.forEachIndexed { i, item ->
                val row = item.row
                val open = appOf(row)?.let { (phone, pkg) -> { onOpenApp(phone, pkg) } }
                val who = if (several) item.name else ""
                // "Leo got home", "Leo tried Chrome": the row's own child, whoever the Inbox was opened from.
                CompositionLocalProvider(LocalAsker provides item.name.ifBlank { str(R.string.p_your_child) }) {
                    when (row) {
                        is FeedRow.Place -> AlertRow(
                            row.item,
                            item.childKey,
                            placeMomentOf(row)?.let { (phone, at) -> { onOpenPlace(phone, at) } },
                        )
                        is FeedRow.Answered -> AnsweredRow(row.request, icons[row.request.appPackage], who, open)
                        is FeedRow.Message -> MessageRow(row.message, who)
                        is FeedRow.Blocked -> BlockedRow(row.attempt, icons[row.attempt.appPackage], open)
                    }
                }
                if (i != rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .padding(start = 74.dp, end = 16.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AppTheme.colors.separator),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertRow(item: AlertItem, childKey: String, onReplay: (() -> Unit)?) {
    val event = item.event
    val entered = event.transition == GeofenceTransition.ENTER
    FeedLine(
        // An arrival leads with the child's face, as in the prototype's Inbox.
        lead = { Avatar(LocalAsker.current, null, Modifier.padding(horizontal = 3.dp), size = 38.dp, childId = childKey) },
        // "Leo got home", "Leo left School"; a place that isn't saved keeps its own words.
        title = if (item.known && item.placeName != null) {
            arrivalLine(LocalAsker.current, entered, item.placeName, "", home = isHomePlace(item.placeName, ""))
        } else {
            placeAlertTitle(entered, item.known, item.placeName)
        },
        detail = listOf(item.phone),
        time = timeLabel(event.timestampMillis),
        onOpen = onReplay,
        openLabel = str(R.string.qg_replay_that_moment),
    )
}

/** An answered ask: what was asked, app first, who asked ([who]; blank: not said) and what was decided under it, and when at the end. */
@Composable
private fun AnsweredRow(request: TimeRequest, icon: String?, who: String, onOpen: (() -> Unit)?) {
    val approved = request.status == RequestStatus.APPROVED
    val status = if (approved) Icons.Filled.CheckCircle else Icons.Filled.Cancel
    FeedLine(
        lead = {
            if (AskText.isAboutApp(request.kind, request.appLabel)) AppTile(icon, request.appLabel, status, approved)
            else StatusTile(status, approved)
        },
        title = AskText.cardTitle(request.kind, request.appLabel, request.minutes),
        detail = listOf(
            who,
            answeredDetail(
                approved, request.grantUntilMillis, request.respondedAtMillis, request.phone, request.givenByParent,
                withTime = false,
            ),
        ),
        time = answeredTime(approved, request.grantUntilMillis, request.respondedAtMillis),
        onOpen = onOpen,
    )
}

/** "I'm on my way" from the child's phone, or "Asked for help"; [who] sent it stands under it (blank: not said). */
@Composable
private fun MessageRow(message: HomeMessage, who: String) {
    val help = message.kind == HomeMessageKind.HELP
    FeedLine(
        lead = { StatusTile(if (help) OkIcons.Siren else OkIcons.Chat, highlight = true) },
        title = homeMessageText(message.kind),
        detail = listOf(who, str(R.string.msg_from_their_phone)),
        time = timeLabel(message.createdAtMillis),
    )
}

/** "Leo tried Chrome, 3 times" (blocked), and why under it. */
@Composable
private fun BlockedRow(attempt: BellLog.Attempt, icon: String?, onOpen: (() -> Unit)?) {
    FeedLine(
        lead = {
            if (attempt.label.isNotBlank()) AppTile(icon, attempt.label, Icons.Filled.Block, highlight = false)
            else StatusTile(Icons.Filled.Block, highlight = false)
        },
        title = triedLine(LocalAsker.current, attempt.label, attempt.reason, attempt.count),
        detail = listOf(attempt.reason),
        time = timeLabel(attempt.atMillis),
        onOpen = onOpen,
    )
}

/** A tinted tile with a status icon, for rows not about one app. */
@Composable
private fun StatusTile(icon: ImageVector, highlight: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (highlight) AppTheme.colors.accent.copy(alpha = 0.16f)
                else AppTheme.colors.separator.copy(alpha = 0.5f),
            ),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (highlight) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** The app's icon, as on the ask cards, with a small status badge on its corner. */
@Composable
private fun AppTile(icon: String?, label: String, status: ImageVector, highlight: Boolean) {
    Box(modifier = Modifier.size(46.dp)) {
        AppIcon(icon, label, size = 42.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(20.dp)
                .clip(CircleShape)
                .background(AppTheme.colors.card)
                .border(1.5.dp, AppTheme.colors.card, CircleShape),
        ) {
            Icon(
                status,
                contentDescription = null,
                tint = if (highlight) AppTheme.colors.accent else AppTheme.colors.secondaryLabel,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * One row: what leads it, a title with a quieter line under it, and the time at the end ([time]; blank: none).
 * With [onOpen] the whole row is a button: it opens the app it is about, or what [openLabel] says.
 */
@Composable
private fun FeedLine(
    lead: @Composable () -> Unit,
    title: String,
    detail: List<String>,
    time: String = "",
    onOpen: (() -> Unit)? = null,
    openLabel: String = str(R.string.pv_open_its_rule),
) {
    val tap = if (onOpen == null) {
        Modifier
    } else {
        Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).then(tap).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        lead()
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val second = detail.filter { it.isNotBlank() }.joinToString(" · ")
            if (second.isNotBlank()) {
                Text(
                    second,
                    style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (time.isNotBlank()) {
            Text(
                time,
                style = OkType.small.copy(fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                maxLines = 1,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}
