package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText

/**
 * An ask waiting for an answer (prototype "Inbox"): a card in the child's colour
 * with their face, what they ask for and how long ago, then Not now beside the
 * wider Approve.
 */
@Composable
internal fun RequestCard(
    request: TimeRequest,
    childKey: String,
    now: Long,
    approveLabel: String,
    onApprove: () -> Unit,
    onOptions: (() -> Unit)?,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val asker = LocalAsker.current
    val dark = AppTheme.colors.dark
    val tint = childColorOf(childKey)
    val ink = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ASK_SHAPE)
            .background(Brush.linearGradient(listOf(tint.from(dark), lerp(tint.from(dark), tint.to(dark), ASK_BLEND))))
            .padding(bottom = 13.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = FACE_PLATE))) {
                Avatar(asker, null, size = 58.dp, childId = childKey)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    AskText.cardTitle(request.kind, request.appLabel, request.minutes),
                    style = OkType.label.copy(fontSize = 17.sp, lineHeight = 21.sp),
                    fontWeight = OkWeight.Title,
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        asker,
                        request.phone.ifBlank { null }?.let { str(R.string.pg_on_x, it) },
                        agoLabel(request.createdAtMillis, now).ifBlank { null },
                    ).joinToString(" · "),
                    style = OkType.small.copy(fontSize = 14.5.sp),
                    color = if (dark) AppTheme.colors.secondaryLabel else ASK_SECOND,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 13.dp)) {
            AskButton(str(R.string.p_not_now), if (dark) AppTheme.colors.card else Color.White, ink, onNotNow, Modifier.weight(1f))
            AskButton(approveLabel, AppTheme.colors.primary, AppTheme.colors.onPrimary, onApprove, Modifier.weight(APPROVE_WIDTH))
        }
        if (onOptions != null) {
            Text(
                str(R.string.p_other_options),
                color = if (dark) ink else AppTheme.colors.accent,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 3.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOptions)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

/** One of an ask's two answers: 50 dp tall, as the prototype's pair. */
@Composable
private fun AskButton(text: String, fill: Color, ink: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(50.dp)
            .clip(ASK_BUTTON_SHAPE)
            .background(fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(text, style = OkType.label.copy(fontSize = 17.sp), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val ASK_SHAPE = RoundedCornerShape(26.dp)
private val ASK_BUTTON_SHAPE = RoundedCornerShape(18.dp)

/** How far the card's fill runs from the child's first colour towards the second. */
private const val ASK_BLEND = 0.6f

/** The white plate behind the face. */
private const val FACE_PLATE = 0.65f

/** Approve is this much wider than Not now (prototype: 1fr 1.55fr). */
private const val APPROVE_WIDTH = 1.55f

/** The second line on the light card. */
private val ASK_SECOND = Color(0xFF46526B)
