package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.OkActionTile
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.FocusKind
import com.shahaabapps.watchdog.feature.home.HomeSheet
import com.shahaabapps.watchdog.feature.home.QuickAction
import com.shahaabapps.watchdog.feature.home.heldAction
import com.shahaabapps.watchdog.feature.home.shownFocus
import com.shahaabapps.watchdog.feature.kids.LocalDeviceKind
import com.shahaabapps.watchdog.feature.kids.deviceIcon
import com.shahaabapps.watchdog.feature.kids.deviceKindName

/** What letting go of Close apps (or Open apps) on the child's figure does. */
internal enum class CloseDrop { CLOSE, OPEN, ASK }

/**
 * What a drop of Close apps does, as on Home: it closes the apps for an hour, or opens them while they are
 * closed ([opens]: the action said so when it was picked up). The sheet asks instead while it is not known
 * what closes the apps now, at bedtime, and when that changed while the action was carried.
 */
internal fun closeDrop(summary: ChildSummary?, grants: GrantsNow?, opens: Boolean): CloseDrop {
    if (summary == null || grants == null) return CloseDrop.ASK
    val kind = shownFocus(summary.focus, opened = grants.stayUp)?.kind
    val shut = kind == FocusKind.CLOSED
    return when {
        kind == FocusKind.BEDTIME || shut != opens -> CloseDrop.ASK
        shut -> CloseDrop.OPEN
        else -> CloseDrop.CLOSE
    }
}

/**
 * Ring, Close apps, See screen and the device's own page. A tap opens each. The first three can also be
 * picked up and carried to the child's figure on the cover, which does them at once ([SummaryActions.drop]).
 */
@Composable
internal fun ChildActionRow(closed: Boolean, actions: SummaryActions, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    val ring = QuickAction(HomeSheet.RING, str(R.string.p_ring), OkIcons.Bell, ChildColor.CORAL)
    val apps = if (closed) {
        QuickAction(HomeSheet.CLOSE, str(R.string.p_open_apps), OkIcons.Sun, ChildColor.YELLOW, opens = true)
    } else {
        QuickAction(HomeSheet.CLOSE, str(R.string.p_close_apps), OkIcons.Moon, ChildColor.VIOLET)
    }
    val see = QuickAction(HomeSheet.SCREEN, str(R.string.p_see_screen), OkIcons.Screen, ChildColor.GREEN)
    Row(modifier.fillMaxWidth()) {
        val part = Modifier.weight(1f)
        CarriedTile(ring, Hue.CORAL, actions, actions.ring, part.tourTarget("home.ring"))
        CarriedTile(apps, if (closed) Hue.YELLOW else Hue.VIOLET, actions, actions.closeApps, part)
        CarriedTile(see, Hue.GREEN, actions, actions.seeScreen, part.tourTarget("shot.capture"))
        // The tile is the device's own: a tablet or a computer that said so is called one.
        val kind = LocalDeviceKind.current
        val device = if (kind == null || kind == DeviceKind.PHONE) str(R.string.p_phone) else deviceKindName(kind)
        OkActionTile(
            device,
            deviceIcon(kind),
            Hue.BLUE.fill(dark),
            Hue.BLUE.ink(dark),
            actions.openPhone,
            part.tourTarget("home.phone"),
        )
    }
}

/** One of the actions that can be picked up. It looks like [OkActionTile], and fades while it is being carried. */
@Composable
private fun CarriedTile(action: QuickAction, hue: Hue, actions: SummaryActions, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val dark = AppTheme.colors.dark
    val carried = actions.drag.held?.sheet == action.sheet
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .pressBounce(interaction)
            .clip(TILE_SHAPE)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp)
            .heldAction(action, actions.drag, icon = 60.dp) { let, _ -> actions.drop(let) }
            .alpha(if (carried) CARRIED_ALPHA else 1f),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(60.dp).clip(TILE_SHAPE).background(hue.fill(dark)),
        ) {
            Icon(action.icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(31.dp))
        }
        Text(
            action.label,
            style = OkType.small.copy(fontSize = 15.sp, fontWeight = OkWeight.Label).tracked(TILE_TRACKING),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** The child's figure has no card round it: it only grows a little under a held action, with no rings. */
internal val NO_EDGE: Shape = GenericShape { _, _ -> }

private val TILE_SHAPE = RoundedCornerShape(21.dp)

/** How faint a tile is while its action is being carried. */
private const val CARRIED_ALPHA = 0.35f
private const val TILE_TRACKING = -0.018f
