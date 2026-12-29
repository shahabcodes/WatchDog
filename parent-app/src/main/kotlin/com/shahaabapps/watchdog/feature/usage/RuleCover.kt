package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R

/** What the cover's colour says about the app right now. */
internal enum class CoverTone(val from: Color, val to: Color) {
    /** Open, with time left or no limit. */
    OPEN(OPEN_TOP, OPEN_FOOT),
    /** Today's time is used up. */
    TIME_UP(UP_TOP, UP_FOOT),
    /** Closed outright. */
    CLOSED(CLOSED_TOP, CLOSED_FOOT),
}

/** What the top of an app's page says. */
internal class RuleCoverState(
    val app: InstalledApp?,
    /** "Emma's phone": rules are per child, so the cover says whose. */
    val childPhone: String,
    /** The child's key, for their face on the chip; null shows the words alone. */
    val childKey: String?,
    /** "Used 42m today, 18m left"; "–" until today's use has arrived. */
    val usage: String = "–",
    val tone: CoverTone = CoverTone.OPEN,
)

/** Blue while it can be used, red once today's time is gone, dark when it is closed. */
internal fun coverTone(blocked: Boolean, minutesToday: Int?, limit: Int?): CoverTone = when {
    blocked -> CoverTone.CLOSED
    limit != null && minutesToday != null && minutesToday >= limit -> CoverTone.TIME_UP
    else -> CoverTone.OPEN
}

/**
 * The top of an app's page, edge to edge and under the status bar: Back and whose
 * phone it is, then the app and today's use, on a colour that says how it stands.
 * The page's white sheet rises over its foot.
 */
@Composable
internal fun RuleCover(state: RuleCoverState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(state.tone.from, state.tone.to)))) {
        CoverTop(state, onBack, Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
        // The top of the page's white sheet, with its handle, drawn over the cover's foot.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(COVER_FOOT)
                .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(AppTheme.colors.card),
        ) {
            Box(Modifier.size(width = 42.dp, height = 5.dp).clip(CircleShape).background(AppTheme.colors.separator))
        }
    }
}

@Composable
private fun CoverTop(state: RuleCoverState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = str(R.string.p_back), onClick = onBack),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp).clip(CircleShape).background(GLASS)) {
                    Icon(OkIcons.Back, contentDescription = str(R.string.p_back), tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(GLASS)
                    .padding(start = 5.dp, end = 15.dp),
            ) {
                state.childKey?.let { ChildFace(state.childPhone, it, size = 36.dp) }
                Text(
                    str(R.string.pg_on_x, state.childPhone),
                    style = OkType.label.copy(fontSize = 15.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        val app = state.app ?: return@Column
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(17.dp)).background(Color.White),
            ) {
                AppIcon(base64 = app.icon, label = app.label, size = 48.dp)
            }
            Column(Modifier.padding(start = 16.dp).semantics(mergeDescendants = true) { heading() }) {
                Text(
                    app.label.ifBlank { app.packageName },
                    style = OkType.pageTitle.copy(fontSize = 31.sp, lineHeight = 33.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(state.usage, style = COVER_USAGE, color = Color.White)
            }
        }
    }
}

/** The rounded top of the page's sheet, at the cover's foot. */
private val COVER_FOOT = 22.dp
private val COVER_USAGE = OkType.small.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
private val GLASS = Color(0x38FFFFFF)
private val OPEN_TOP = Color(0xFF3F7DF4)
private val OPEN_FOOT = Color(0xFF1F5FE0)
private val UP_TOP = Color(0xFFE9575C)
private val UP_FOOT = Color(0xFFD23A40)
private val CLOSED_TOP = Color(0xFF3A3D45)
private val CLOSED_FOOT = Color(0xFF24262C)

/** "Used 42m today, 18m left": today's use against the daily [limit] of an app that is not blocked. */
internal fun coverUsage(minutesToday: Int?, limit: Int?): String {
    if (minutesToday == null) return "–"
    val left = when {
        limit == null -> null
        minutesToday >= limit -> str(R.string.p_time_is_up_2)
        else -> str(R.string.pa_x_left, formatDuration(limit - minutesToday))
    }
    return listOfNotNull(usedTodayLabel(minutesToday), left).joinToString(", ")
}
