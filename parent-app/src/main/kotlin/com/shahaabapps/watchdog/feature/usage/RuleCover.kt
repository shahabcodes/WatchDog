package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf

/** What the top of an app's page says. */
internal class RuleCoverState(
    val app: InstalledApp?,
    /** "Emma's phone": rules are per child, so the cover says whose. */
    val childPhone: String,
    /** The child's key, for their colour; null draws the cover plain. */
    val childKey: String?,
    /** "YouTube: 1 hour a day, not from 9 pm to 7 am."; null while the rule loads. */
    val sentence: String? = null,
    /** "Used 42m today, 18m left"; "–" until today's use has arrived. */
    val usage: String = "–",
)

/**
 * The top of an app's page: Back, then the app on the child's colour with what
 * its rule does right now and today's use.
 */
@Composable
internal fun RuleCover(state: RuleCoverState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val tint = state.childKey?.let { childColorOf(it).brush(dark) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(Shapes.childCard)
            .then(if (tint != null) Modifier.background(tint) else Modifier.background(AppTheme.colors.soft))
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
    ) {
        val second = if (dark) AppTheme.colors.secondaryLabel else COVER_SECOND
        Row(verticalAlignment = Alignment.CenterVertically) {
            OkRoundButton(OkIcons.Back, "Back", onBack)
            val app = state.app ?: return@Row
            AppIcon(base64 = app.icon, label = app.label, size = 52.dp, modifier = Modifier.padding(start = 10.dp, end = 12.dp))
            Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text(
                    app.label.ifBlank { app.packageName },
                    style = OkType.pageTitle.copy(fontSize = 25.sp, lineHeight = 29.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("on ${state.childPhone}", style = OkType.small.copy(fontWeight = OkWeight.Label), color = second)
            }
        }
        if (state.app == null) return@Column
        state.sentence?.let {
            Text(
                it,
                style = OkType.label.copy(fontSize = 17.sp, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 6.dp, top = 10.dp),
            )
        }
        Text(
            state.usage,
            style = OkType.small,
            color = second,
            modifier = Modifier.padding(start = 6.dp, top = 2.dp),
        )
    }
}

/** "Used 42m today, 18m left": today's use against the daily [limit] of an app that is not blocked. */
internal fun coverUsage(minutesToday: Int?, limit: Int?): String {
    if (minutesToday == null) return "–"
    val left = when {
        limit == null -> null
        minutesToday >= limit -> "time is up"
        else -> "${formatDuration(limit - minutesToday)} left"
    }
    return listOfNotNull(usedTodayLabel(minutesToday), left).joinToString(", ")
}

private val COVER_SECOND = Color(0xFF33415F)
