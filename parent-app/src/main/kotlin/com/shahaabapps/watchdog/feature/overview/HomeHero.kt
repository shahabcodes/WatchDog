package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLocation
import com.shahaabapps.core.ui.components.Avatar
import com.shahaabapps.core.ui.theme.AppFonts
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.util.CoordinatesPill
import com.shahaabapps.watchdog.util.MapStyle
import com.shahaabapps.watchdog.util.OpenFreeMapSnapshot
import kotlin.math.round

/**
 * Full-bleed hero: the live map fills the top of the screen (behind the status
 * bar) with the name pill and notifications bell overlaid on top, and the
 * place/battery status over a bottom scrim.
 */
@Composable
internal fun HomeHero(
    location: ChildLocation?,
    /** Null until the saved places have answered: then nothing is said about where they are. */
    place: PlaceNow?,
    /** What they are near (a named place or a street) when at no saved place; null when unknown. */
    near: String?,
    online: Boolean,
    lastSeenMillis: Long,
    batteryPercent: Int,
    childName: String,
    avatarSeed: String,
    waitingAsks: Int,
    mapStyle: MapStyle,
    onOpenSwitcher: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit,
    /** The child's phone data hasn't arrived yet: say so instead of "Offline", "Location unknown". */
    loading: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .tourTarget("home.hero")
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .clickable(onClick = onOpenMap),
    ) {
        if (location != null) {
            // Round to ~1 m so GPS jitter doesn't keep re-rendering the GL snapshot.
            OpenFreeMapSnapshot(
                lat = round(location.latitude * 100_000) / 100_000,
                lng = round(location.longitude * 100_000) / 100_000,
                zoom = 18.5,
                dotColor = AppTheme.colors.accent,
                style = mapStyle,
                modifier = Modifier.fillMaxSize(),
            )
            // The same avatar pin as the Map tab (initial on the child's colours),
            // drawn over the snapshot's own centre dot, so parents learn one marker.
            HeroPin(childName, avatarSeed, Modifier.align(Alignment.Center))
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            }
        }
        // Overlaid name pill + notifications bell.
        HomeTopRow(
            childName = childName,
            avatarSeed = avatarSeed,
            waitingAsks = waitingAsks,
            onOpenSwitcher = onOpenSwitcher,
            onOpenAlerts = onOpenAlerts,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        )
        // Status overlay. The scrim is the column's own background, so it grows with
        // the text: a fixed 150 dp one was nearly clear behind "Online" at large font
        // sizes, and white text was unreadable over a busy light map.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        SCRIM_SOLID_FROM to Color.Black.copy(alpha = SCRIM_MID),
                        1f to Color.Black.copy(alpha = SCRIM_BOTTOM),
                    ),
                )
                .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg, top = SCRIM_LEAD)
                .tourTarget("home.status"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(if (online) AppTheme.colors.success else Color.White.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.width(6.dp))
                // "Online" beside "updated 26 min ago" read as a contradiction:
                // offline now says when the phone was last heard from.
                Text(
                    when {
                        loading -> "Connecting…"
                        online -> "Online"
                        lastSeenMillis > 0 -> "Last seen ${relativeTime(lastSeenMillis)}"
                        else -> "Offline"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium.copy(shadow = TEXT_SHADOW),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                when {
                    place?.name != null -> "At ${place.name}"
                    location != null && place != null -> heroPlaceTitle(near)
                    loading || location != null -> "Finding $childName…"
                    else -> "Location unknown"
                },
                color = Color.White,
                fontFamily = AppFonts.display,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                style = LocalTextStyle.current.copy(shadow = TEXT_SHADOW),
            )
            val sub = buildString {
                if (batteryPercent > 0) append("$batteryPercent% battery")
                location?.let {
                    if (isNotEmpty()) append(" · ")
                    val age = System.currentTimeMillis() - it.timestampMillis
                    val ago = relativeTime(it.timestampMillis)
                    append(if (age > STALE_LOCATION_MS) "location from $ago" else "updated $ago")
                }
            }
            if (sub.isNotBlank()) {
                Text(sub, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall.copy(shadow = TEXT_SHADOW))
            }
            // Where exactly: a tap opens the point in Google Maps (the rest of the picture opens the Map tab).
            location?.let { CoordinatesPill(it.latitude, it.longitude, onMap = true) }
        }
    }
}

/** The child's avatar as a map pin: white ring and a soft shadow, like the Map tab's pin. */
@Composable
private fun HeroPin(childName: String, avatarSeed: String, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Avatar(
            name = childName,
            photoUrl = null,
            size = 34.dp,
            childId = avatarSeed,
            modifier = Modifier.padding(3.dp),
        )
    }
}

@Composable
private fun HomeTopRow(
    childName: String,
    avatarSeed: String,
    waitingAsks: Int,
    onOpenSwitcher: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // At the largest display sizes the three round buttons left the pill room for
    // only "…", so with two children the parent couldn't tell whose dashboard it
    // was. When the row is narrow the "?" goes (the guide is also in the child
    // sheet) and the pill tightens, so the name keeps its first letters.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = maxWidth < COMPACT_TOP_ROW
        HomeTopRowContent(compact, childName, avatarSeed, waitingAsks, onOpenSwitcher, onOpenAlerts, onOpenSettings)
    }
}

@Suppress("LongParameterList")
@Composable
private fun HomeTopRowContent(
    compact: Boolean,
    childName: String,
    avatarSeed: String,
    waitingAsks: Int,
    onOpenSwitcher: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Avatar + name pill; tap to switch child or add another. It shrinks for a
        // long name (which used to push the bell off the screen).
        Surface(
            shape = CircleShape,
            color = AppTheme.colors.card,
            border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
            modifier = Modifier.weight(1f, fill = false).tourTarget("home.switcher").clip(CircleShape).clickable(onClick = onOpenSwitcher),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(48.dp).padding(start = 6.dp, end = if (compact) 6.dp else 14.dp),
            ) {
                Avatar(name = childName, photoUrl = null, size = if (compact) 32.dp else 36.dp, childId = avatarSeed)
                Spacer(Modifier.width(if (compact) 6.dp else 10.dp))
                Text(
                    childName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(if (compact) 0.dp else 6.dp))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch child", tint = AppTheme.colors.secondaryLabel)
                if (LocalOtherAsks.current > 0) {
                    // Another child has an ask waiting.
                    Box(
                        Modifier.padding(start = 2.dp).size(10.dp).clip(CircleShape).background(AppTheme.colors.destructive)
                            .then(Modifier.androidxSemantics("Another child is asking for something")),
                    )
                }
            }
        }
        // Settings (reachable only through the child switcher before) and the bell, together at the end.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = if (compact) 8.dp else 12.dp)) {
            // This screen's live guide (left out when space is tight; see HomeTopRow).
            if (!compact) {
                ShowMeHowButton(FeatureGuides.DASHBOARD, onMap = true)
                Spacer(Modifier.width(8.dp))
            }
            Surface(
                shape = CircleShape,
                color = AppTheme.colors.card,
                border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
                modifier = Modifier.size(48.dp).tourTarget("home.settings").clickable(onClick = onOpenSettings),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
            Spacer(Modifier.width(8.dp))
            // Notifications bell; the dot shows only while this child has an ask
            // waiting (it was always drawn, so parents learned to ignore it).
            Box {
                Surface(
                    shape = CircleShape,
                    color = AppTheme.colors.card,
                    border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
                    modifier = Modifier.size(48.dp).tourTarget("home.bell").clickable(onClick = onOpenAlerts),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = when (waitingAsks) {
                                0 -> "Notifications"
                                1 -> "Notifications, 1 ask waiting"
                                else -> "Notifications, $waitingAsks asks waiting"
                            },
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                if (waitingAsks > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 11.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(AppTheme.colors.destructive)
                            .border(2.dp, AppTheme.colors.card, CircleShape),
                    )
                }
            }
        }
    }
}

private fun Modifier.androidxSemantics(description: String): Modifier =
    this.semantics { contentDescription = description }

/** Narrower than this, the dashboard's top row drops the "?" so the child's name fits. */
private val COMPACT_TOP_ROW = 360.dp

/** A location older than this is labelled "location from …" rather than "updated …". */
private const val STALE_LOCATION_MS = 10 * 60_000L

/** Clear space above the status text where the scrim fades in from the map. */
private val SCRIM_LEAD = 56.dp
private const val SCRIM_SOLID_FROM = 0.45f
private const val SCRIM_MID = 0.5f
private const val SCRIM_BOTTOM = 0.72f

/** Keeps white text readable where a light map label passes behind it. */
private val TEXT_SHADOW = Shadow(color = Color.Black.copy(alpha = 0.5f), offset = Offset(0f, 1f), blurRadius = 6f)

/**
 * The hero's headline when the child is at none of the saved places: what they
 * are near, or "Outside known areas" when the phone can't name the spot.
 */
internal fun heroPlaceTitle(near: String?): String =
    near?.trim()?.takeIf { it.isNotEmpty() }?.let { "Near $it" } ?: "Outside known areas"
