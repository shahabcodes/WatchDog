package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlinx.coroutines.delay

/** How often the cover checks whether the map has drawn. */
private const val POLL_MS = 250L

/** The cover only shows when loading takes longer than this, so a quick map doesn't flash. */
private const val SHOW_AFTER_MS = 400L

/** After this long without a map, say it can't load (offline, most likely). */
private const val SLOW_MS = 10_000L

/** Tiles follow the style: keep the cover a moment longer so they're in when it fades. */
private const val TILE_GRACE_MS = 600L

private const val SHIMMER_MS = 900
private const val SHIMMER_LOW = 0.15f
private const val SHIMMER_HIGH = 0.45f

/** The note sits below the middle, where the child's pin usually is. */
private val NOTE_OFFSET = 120.dp

/** Whether the map has its style, and so its first tiles, loaded. */
private fun mapReady(controller: OpenFreeMapController): Boolean =
    runCatching { controller.map?.style?.isFullyLoaded == true }.getOrDefault(false)

/**
 * While the map is still loading (it can take a few seconds, longer offline):
 * a soft shimmer over the blank map and a "Loading map…" note, or, if it doesn't
 * load, a note that it can't right now. Doesn't take touches, and leaves the
 * child's pin visible.
 */
@Composable
internal fun MapLoadingCover(controller: OpenFreeMapController, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(controller) {
        var waited = 0L
        while (!mapReady(controller)) {
            delay(POLL_MS)
            waited += POLL_MS
            if (waited >= SHOW_AFTER_MS) visible = true
            if (waited >= SLOW_MS) slow = true
        }
        if (visible) delay(TILE_GRACE_MS)
        visible = false
    }
    val reduced = rememberReducedMotion()
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            val shimmer = if (reduced) {
                SHIMMER_LOW
            } else {
                val transition = rememberInfiniteTransition(label = "mapShimmer")
                val alpha by transition.animateFloat(
                    initialValue = SHIMMER_LOW,
                    targetValue = SHIMMER_HIGH,
                    animationSpec = infiniteRepeatable(tween(SHIMMER_MS), RepeatMode.Reverse),
                    label = "mapShimmerAlpha",
                )
                alpha
            }
            Box(Modifier.fillMaxSize().background(AppTheme.colors.separator.copy(alpha = shimmer)))
            Surface(
                shape = RoundedCornerShape(50),
                color = AppTheme.colors.card,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = NOTE_OFFSET)
                    .padding(horizontal = Spacing.xl)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = 10.dp),
                ) {
                    if (!slow) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = AppTheme.colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.padding(start = if (slow) 0.dp else Spacing.sm)) {
                        Text(
                            if (slow) str(R.string.p_the_map_cant_load_right_now) else str(R.string.p_loading_map),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (slow) {
                            Text(
                                str(R.string.p_check_the_connection_places_and),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppTheme.colors.secondaryLabel,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A soft fade behind the status bar, in the app's background colour, so the
 * clock and icons stay readable over map labels (the bar's icons already follow
 * the app's theme).
 */
@Composable
internal fun StatusBarScrim(modifier: Modifier = Modifier) {
    val base = AppTheme.colors.groupedBackground
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(base.copy(alpha = SCRIM_TOP)),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(SCRIM_FADE)
                .background(Brush.verticalGradient(listOf(base.copy(alpha = SCRIM_TOP), Color.Transparent))),
        )
    }
}

private const val SCRIM_TOP = 0.7f
private val SCRIM_FADE = 16.dp
