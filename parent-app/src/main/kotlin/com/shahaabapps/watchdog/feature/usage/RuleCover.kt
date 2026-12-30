package com.shahaabapps.watchdog.feature.usage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.overview.coverBrush

/** What the cover's colour says about the app right now: deep at the top, paler toward the foot. */
@Suppress("MagicNumber") // A table of the design's colours.
internal enum class CoverTone(val colors: List<Color>) {
    /** Open, with time left or no limit. */
    OPEN(listOf(Color(0xFF1C4FBF), Color(0xFF2D6BEA), Color(0xFF7FAEFF))),
    /** Today's time is used up. */
    TIME_UP(listOf(Color(0xFFB8322E), Color(0xFFDD4B44), Color(0xFFF59088))),
    /** Closed outright. */
    CLOSED(listOf(Color(0xFF24262C), Color(0xFF3A3D45), Color(0xFF6B6F7A))),
}

/** What the top of an app's page says. */
internal class RuleCoverState(
    val app: InstalledApp?,
    /** "Emma": rules are per child, so the cover says whose. */
    val childName: String,
    /** The child's key, for their face on the chip; null shows the name alone. */
    val childKey: String?,
    /** "42m used today, 18m left"; "–" until today's use has arrived. */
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
 * app it is, then the app's icon (76, ringed in white) beside its name and today's
 * use, on a colour that says how it stands, with two pale discs of light. The page's
 * white sheet rises over its foot.
 */
@Composable
internal fun RuleCover(state: RuleCoverState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier.fillMaxWidth().clipToBounds().drawBehind {
            drawRect(coverBrush(state.tone.colors, size))
            // Two pale discs of light at the end side, one inside the other.
            val centre = Offset(if (rtl) DISC_IN.toPx() else size.width - DISC_IN.toPx(), DISC_DOWN.toPx())
            drawCircle(DISC_FAR, radius = DISC_FAR_RADIUS.toPx(), center = centre)
            drawCircle(DISC_NEAR, radius = DISC_NEAR_RADIUS.toPx(), center = centre)
        },
    ) {
        Column {
            CoverTop(state, onBack, Modifier.statusBarsPadding().padding(top = 6.dp, bottom = 10.dp))
            // The top of the page's white sheet, with its handle, drawn over the cover's foot.
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(COVER_FOOT)
                    .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                    .background(AppTheme.colors.card),
            ) {
                Box(
                    Modifier
                        .padding(top = 9.dp)
                        .size(width = 42.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(AppTheme.colors.strongLine),
                )
            }
        }
    }
}

@Composable
private fun CoverTop(state: RuleCoverState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(GLASS)
                    .clickable(role = Role.Button, onClickLabel = str(R.string.p_back), onClick = onBack),
            ) {
                Icon(OkIcons.Back, contentDescription = str(R.string.p_back), tint = Color.White, modifier = Modifier.size(22.dp))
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
                state.childKey?.let { ChildFace(state.childName, it, size = 36.dp) }
                Text(
                    state.childName,
                    style = OkType.label.copy(fontSize = 15.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        val app = state.app ?: return@Column
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 10.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.bounceIn(app.packageName).size(ICON_RINGED).clip(RoundedCornerShape(25.dp)).background(RING),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(ICON_SIZE).clip(RoundedCornerShape(21.dp)).background(Color.White),
                ) {
                    AppIcon(base64 = app.icon, label = app.label, size = ICON_SIZE)
                }
            }
            Column(Modifier.padding(start = 12.dp).semantics(mergeDescendants = true) { heading() }) {
                Text(
                    app.label.ifBlank { app.packageName },
                    style = OkType.pageTitle.copy(fontSize = 31.sp, lineHeight = 33.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(state.usage, style = COVER_USAGE, color = Color.White, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** The icon lands with a bounce when the page of [app] opens: small, then a little too big, then its own size. */
@Composable
private fun Modifier.bounceIn(app: String): Modifier {
    if (rememberReducedMotion()) return this
    val scale = remember(app) { Animatable(BOUNCE_FROM) }
    LaunchedEffect(app) {
        scale.animateTo(
            1f,
            keyframes {
                durationMillis = BOUNCE_MS
                BOUNCE_FROM at 0
                BOUNCE_OVER at BOUNCE_OVER_MS
            },
        )
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** The icon's bounce: from 0.4 of its size to 1.1 at 60% of the way, home after 460 ms. */
private const val BOUNCE_MS = 460
private const val BOUNCE_OVER_MS = 276
private const val BOUNCE_FROM = 0.4f
private const val BOUNCE_OVER = 1.1f

/** The rounded top of the page's sheet, at the cover's foot: the sheet's own 26 of room above its first line. */
private val COVER_FOOT = 26.dp
private val ICON_SIZE = 76.dp

/** The icon with its 4 dp white ring. The name starts 16 from the icon, so 12 from the ring. */
private val ICON_RINGED = 84.dp
private val COVER_USAGE = OkType.small.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
private val GLASS = Color(0x38FFFFFF)
private val RING = Color(0xE6FFFFFF)
private val DISC_FAR = Color(0x26FFFFFF)
private val DISC_NEAR = Color(0x2BFFFFFF)
private val DISC_FAR_RADIUS = 165.dp
private val DISC_NEAR_RADIUS = 115.dp

/** Where both discs are centred: in from the end edge, and down from the top. */
private val DISC_IN = 105.dp
private val DISC_DOWN = 211.dp

/**
 * "42m used today, 18m left": today's use against the daily [limit] of an app that is not closed
 * (pass null for one that is, or that has no limit).
 */
internal fun coverUsage(minutesToday: Int?, limit: Int?): String {
    if (minutesToday == null) return "–"
    val used = if (minutesToday == 0) str(R.string.p_not_used_today) else str(R.string.py_x_used_today, formatDuration(minutesToday))
    val left = when {
        limit == null -> null
        minutesToday >= limit -> str(R.string.p_time_is_up_2)
        else -> str(R.string.pa_x_left, formatDuration(limit - minutesToday))
    }
    return listOfNotNull(used, left).commaJoined()
}
