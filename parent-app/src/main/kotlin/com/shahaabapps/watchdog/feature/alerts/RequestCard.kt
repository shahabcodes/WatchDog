package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText

/**
 * An ask waiting for an answer: the app's icon with the child's avatar on it,
 * "YouTube — supervised", "Leo · 2 min ago", then Approve / Not now.
 */
@Composable
internal fun RequestCard(
    request: TimeRequest,
    icon: String?,
    childKey: String,
    now: Long,
    approveLabel: String,
    onApprove: () -> Unit,
    onOptions: (() -> Unit)?,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val asker = LocalAsker.current
    val aboutApp = AskText.isAboutApp(request.kind, request.appLabel)
    Surface(
        // An ask stands out from the history by its pale blue, not by an outline.
        shape = RoundedCornerShape(24.dp),
        color = AppTheme.colors.selected,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(50.dp)) {
                    if (aboutApp) {
                        AppIcon(icon, request.appLabel, size = 44.dp)
                        Avatar(
                            asker, null,
                            size = 22.dp,
                            childId = childKey,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .border(2.dp, AppTheme.colors.card, CircleShape),
                        )
                    } else {
                        Avatar(asker, null, size = 44.dp, childId = childKey)
                    }
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        AskText.cardTitle(request.kind, request.appLabel, request.minutes),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            asker,
                            request.phone.ifBlank { null }?.let { str(R.string.pg_on_x, it) },
                            agoLabel(request.createdAtMillis, now).ifBlank { null },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppTheme.colors.accent)
                        .clickable(onClick = onApprove),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(approveLabel, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, AppTheme.colors.cardBorder), RoundedCornerShape(14.dp))
                        .clickable(onClick = onNotNow),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(str(R.string.p_not_now), color = AppTheme.colors.secondaryLabel, fontWeight = FontWeight.Bold)
                }
            }
            if (onOptions != null) {
                Text(
                    str(R.string.p_other_options),
                    color = AppTheme.colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOptions)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}
