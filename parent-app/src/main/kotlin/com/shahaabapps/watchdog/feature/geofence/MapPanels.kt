package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.IconEmpty
import kotlinx.coroutines.delay

// Panels over the map: the waiting-for-a-fix card.

/**
 * No location yet: a card over the map, once [show] has held for a moment, so it
 * doesn't flash while the first fix is still loading. A [computer] never sends one, and the card says so.
 */
@Composable
internal fun WaitingForFixCard(show: Boolean, modifier: Modifier = Modifier, computer: Boolean = false) {
    var waitedForFix by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(1_500); waitedForFix = true }
    AnimatedVisibility(
        visible = waitedForFix && show,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Surface(shape = RoundedCornerShape(22.dp), color = AppTheme.colors.card, shadowElevation = 6.dp) {
            IconEmpty(
                icon = OkIcons.Pin,
                title = str(if (computer) R.string.pw_a_computer_has_no_place else R.string.p_waiting_for_a_location),
                body = str(if (computer) R.string.pw_okiddo_kids_does_not_send_it else R.string.p_it_appears_once_your_childs_phone),
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
        }
    }
}
