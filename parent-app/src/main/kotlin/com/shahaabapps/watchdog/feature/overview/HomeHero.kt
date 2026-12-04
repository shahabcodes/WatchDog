package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    place: String?,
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
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
            }
        }
        // Bottom scrim so the white status text stays legible over the map.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                    ),
                ),
        )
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
        // Status overlay.
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.lg).tourTarget("home.status")) {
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
                        online -> "Online"
                        lastSeenMillis > 0 -> "Last seen ${relativeTime(lastSeenMillis)}"
                        else -> "Offline"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                when {
                    place != null -> "At $place"
                    location != null -> "Outside known areas"
                    else -> "Location unknown"
                },
                color = Color.White,
                fontFamily = AppFonts.display,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
            )
            val sub = buildString {
                if (batteryPercent > 0) append("$batteryPercent% battery")
                location?.let {
                    if (isNotEmpty()) append(" · ")
                    val age = System.currentTimeMillis() - it.timestampMillis
                    append(if (age > STALE_LOCATION_MS) "location from ${relativeTime(it.timestampMillis)}" else "updated ${relativeTime(it.timestampMillis)}")
                }
            }
            if (sub.isNotBlank()) {
                Text(sub, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
        }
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        // Avatar + name pill; tap to switch child or add another. It shrinks for a
        // long name (which used to push the bell off the screen).
        Surface(
            shape = CircleShape,
            color = AppTheme.colors.card,
            border = BorderStroke(1.dp, AppTheme.colors.separator),
            modifier = Modifier.weight(1f, fill = false).tourTarget("home.switcher").clip(CircleShape).clickable(onClick = onOpenSwitcher),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(48.dp).padding(start = 6.dp, end = 14.dp),
            ) {
                Avatar(name = childName, photoUrl = null, size = 36.dp, childId = avatarSeed)
                Spacer(Modifier.width(10.dp))
                Text(
                    childName,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
            // This screen's live guide.
            ShowMeHowButton(FeatureGuides.DASHBOARD, onMap = true)
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = AppTheme.colors.card,
                border = BorderStroke(1.dp, AppTheme.colors.separator),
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
                    border = BorderStroke(1.dp, AppTheme.colors.separator),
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

@Composable
private fun StatusHero(
    location: ChildLocation?,
    place: String?,
    online: Boolean,
    batteryPercent: Int,
    deviceModel: String,
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = AppTheme.colors.card,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, AppTheme.colors.separator),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onOpenMap),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                if (location != null) {
                    OpenFreeMapSnapshot(
                        lat = location.latitude,
                        lng = location.longitude,
                        zoom = 17.5,
                        dotColor = AppTheme.colors.accent,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AppTheme.colors.secondaryLabel)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AppTheme.colors.card)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier.size(8.dp).clip(CircleShape)
                            .background(if (online) AppTheme.colors.success else AppTheme.colors.secondaryLabel),
                    )
                    Text(
                        if (online) "Online" else "Offline",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                val headline = when {
                    place != null -> "At $place"
                    location != null -> "Outside known areas"
                    else -> "Location unknown"
                }
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineMedium,
                )
                val sub = buildString {
                    append(if (online) "Online" else "Offline")
                    if (batteryPercent > 0) append(" · $batteryPercent% battery")
                    location?.let {
                        append(" · updated ${relativeTime(it.timestampMillis)}")
                    }
                }
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                }
            }
        }
    }
}

private fun Modifier.androidxSemantics(description: String): Modifier =
    this.semantics { contentDescription = description }

/** A location older than this is labelled "location from …" rather than "updated …". */
private const val STALE_LOCATION_MS = 10 * 60_000L
