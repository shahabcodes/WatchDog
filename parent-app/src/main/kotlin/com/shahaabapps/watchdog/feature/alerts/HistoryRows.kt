package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.firebase.request.givenByParent
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.HomeMessage
import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog
import com.shahaabapps.watchdog.messaging.homeMessageText

/**
 * One card of history rows (places, answered asks, blocked attempts), divided by
 * hairlines. Rows about an app lead with it and show its icon ([icons]: package
 * to Base64 PNG); the header already names the child, so rows don't.
 */
@Composable
internal fun FeedCard(rows: List<FeedRow>, icons: Map<String, String>, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = if (AppTheme.colors.dark) BorderStroke(1.dp, AppTheme.colors.cardBorder) else null,
        shadowElevation = if (AppTheme.colors.dark) 0.dp else 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            rows.forEachIndexed { i, row ->
                when (row) {
                    is FeedRow.Place -> AlertRow(row.item)
                    is FeedRow.Answered -> AnsweredRow(row.request, icons[row.request.appPackage])
                    is FeedRow.Message -> MessageRow(row.message)
                    is FeedRow.Blocked -> BlockedRow(row.attempt, icons[row.attempt.appPackage])
                }
                if (i != rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AppTheme.colors.separator.copy(alpha = 0.6f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertRow(item: AlertItem) {
    val event = item.event
    val entered = event.transition == GeofenceTransition.ENTER
    FeedLine(
        lead = { StatusTile(if (entered) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout, entered) },
        title = placeAlertTitle(entered, item.known, item.placeName),
        detail = listOf(timeLabel(event.timestampMillis), item.phone),
    )
}

/** An answered ask: what was asked, app first, then what was decided and when ("Not now · 2:09 PM"). */
@Composable
private fun AnsweredRow(request: TimeRequest, icon: String?) {
    val approved = request.status == RequestStatus.APPROVED
    val status = if (approved) Icons.Filled.CheckCircle else Icons.Filled.Cancel
    FeedLine(
        lead = {
            if (AskText.isAboutApp(request.kind, request.appLabel)) AppTile(icon, request.appLabel, status, approved)
            else StatusTile(status, approved)
        },
        title = AskText.cardTitle(request.kind, request.appLabel, request.minutes),
        detail = listOf(
            answeredDetail(approved, request.grantUntilMillis, request.respondedAtMillis, request.phone, request.givenByParent),
        ),
    )
}

/** "I'm on my way" from the child's phone, or "Asked for help". */
@Composable
private fun MessageRow(message: HomeMessage) {
    val help = message.kind == HomeMessageKind.HELP
    FeedLine(
        lead = { StatusTile(if (help) OkIcons.Siren else OkIcons.Chat, highlight = true) },
        title = homeMessageText(message.kind),
        detail = listOf(str(R.string.msg_from_their_phone), timeLabel(message.createdAtMillis)),
    )
}

/** "Chrome — tried to open" (blocked, and why). */
@Composable
private fun BlockedRow(attempt: BellLog.Attempt, icon: String?) {
    FeedLine(
        lead = {
            if (attempt.label.isNotBlank()) AppTile(icon, attempt.label, Icons.Filled.Block, highlight = false)
            else StatusTile(Icons.Filled.Block, highlight = false)
        },
        title = blockedTitle(attempt.label, attempt.reason),
        detail = listOf(
            attempt.reason,
            attemptsLabel(attempt.count, attempt.reason),
            timeLabel(attempt.atMillis),
        ),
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

@Composable
private fun FeedLine(lead: @Composable () -> Unit, title: String, detail: List<String>) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    ) {
        lead()
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail.filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}
