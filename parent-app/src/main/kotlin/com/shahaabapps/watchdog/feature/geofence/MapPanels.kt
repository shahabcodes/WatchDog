package com.shahaabapps.watchdog.feature.geofence

import android.graphics.PointF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.AnimatedEmpty
import com.shahaabapps.watchdog.util.OpenFreeMapController
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory

// Panels over the map: the waiting-for-a-fix card, the area drawing bar, and framing above a sheet.

/**
 * No location yet: a card over the map, once [show] has held for a moment, so it
 * doesn't flash while the first fix is still loading.
 */
@Composable
internal fun WaitingForFixCard(show: Boolean, modifier: Modifier = Modifier) {
    var waitedForFix by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1_500); waitedForFix = true }
    AnimatedVisibility(
        visible = waitedForFix && show,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = AppTheme.colors.card, shadowElevation = 6.dp) {
            AnimatedEmpty(
                anim = Anim.PAW_PIN,
                title = str(R.string.p_waiting_for_a_location),
                body = str(R.string.p_it_appears_once_your_childs_phone),
                size = 110.dp,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }
    }
}

/** While outlining an area: how many points, Undo, Clear and Save. */
@Composable
internal fun AreaDraftBar(
    points: Int,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppTheme.colors.card,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.padding(Spacing.sm),
        ) {
            Text(
                pointsLabel(points),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = Spacing.sm),
            )
            IconButton(onClick = onUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = str(R.string.p_undo_last_point))
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = str(R.string.p_clear_all))
            }
            ExtendedFloatingActionButton(
                onClick = onSave,
                icon = { Icon(Icons.Filled.Check, contentDescription = null) },
                text = { Text(str(R.string.p_save_area)) },
                expanded = points >= 3,
            )
        }
    }
}

/** Where [showAboveSheet] puts the point: this far down the map view. */
private const val ABOVE_SHEET_FRACTION = 0.25f
private const val ABOVE_SHEET_ANIMATION_MS = 500

/**
 * Moves the camera so [lat]/[lng] sits in the upper part of the screen, above a
 * half-height sheet, keeping the zoom.
 */
internal fun showAboveSheet(controller: OpenFreeMapController, lat: Double, lng: Double) {
    val map = controller.map ?: return
    val point = controller.toScreen(lat, lng) ?: return
    // The camera target projects to the middle of the map view, giving its size.
    val target0 = map.cameraPosition.target ?: return
    val mid = controller.toScreen(target0.latitude, target0.longitude) ?: return
    val height = mid.y * 2f
    if (height <= 0f) return
    // Shift the camera so the point lands a quarter of the way down, horizontally centered.
    val target = map.projection.fromScreenLocation(
        PointF(point.x, mid.y + (point.y - height * ABOVE_SHEET_FRACTION)),
    )
    map.animateCamera(
        CameraUpdateFactory.newLatLng(target),
        ABOVE_SHEET_ANIMATION_MS,
    )
}
