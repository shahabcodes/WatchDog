package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.GeofenceTransition
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.messaging.AskText
import com.shahaabapps.watchdog.messaging.BellLog

/** One card of history rows (places, answered asks, blocked attempts), divided by hairlines. */
@Composable
internal fun FeedCard(rows: List<FeedRow>, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AppTheme.colors.card,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            rows.forEachIndexed { i, row ->
                when (row) {
                    is FeedRow.Place -> AlertRow(row.item)
                    is FeedRow.Answered -> AnsweredRow(row.request)
                    is FeedRow.Blocked -> BlockedRow(row.attempt)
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
        icon = if (entered) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
        highlight = entered,
        title = placeAlertTitle(entered, item.known, item.placeName),
        detail = listOf(timeLabel(event.timestampMillis), item.phone),
    )
}

/** An answered ask: what was asked, what was decided and when ("Not now · 2:09 PM"). */
@Composable
private fun AnsweredRow(request: TimeRequest) {
    val approved = request.status == RequestStatus.APPROVED
    val asked = AskText.asks(request.kind, request.appLabel, request.minutes).replaceFirst("asks", "asked")
    FeedLine(
        icon = if (approved) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
        highlight = approved,
        title = "${LocalAsker.current} $asked",
        detail = listOf(answeredDecision(approved, request.grantUntilMillis), timeLabel(request.respondedAtMillis), request.phone),
    )
}

/** "Leo tried to open Chrome" (blocked, and why). */
@Composable
private fun BlockedRow(attempt: BellLog.Attempt) {
    FeedLine(
        icon = Icons.Filled.Block,
        highlight = false,
        title = blockedTitle(LocalAsker.current, attempt.label, attempt.reason),
        detail = listOf(
            attempt.reason,
            attemptsLabel(attempt.count, attempt.reason),
            timeLabel(attempt.atMillis),
        ),
    )
}

@Composable
private fun FeedLine(icon: ImageVector, highlight: Boolean, title: String, detail: List<String>) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    ) {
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
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(
                detail.filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
            )
        }
    }
}
