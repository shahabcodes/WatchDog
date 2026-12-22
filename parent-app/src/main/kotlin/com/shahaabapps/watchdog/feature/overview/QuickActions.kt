package com.shahaabapps.watchdog.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.tour.tourTarget

/** Four quick-action tiles, all the same weight (Ring, the loudest action, used to stand out as if it were on). */
@Composable
internal fun QuickActions(
    onRing: () -> Unit,
    onLocate: () -> Unit,
    onRefresh: () -> Unit,
    onFocus: () -> Unit,
) {
    // Equal heights: when one label wraps, the other tiles grow with it.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.height(IntrinsicSize.Min)) {
        QuickActionTile("Ring", Icons.Filled.NotificationsActive, onClick = onRing, modifier = Modifier.weight(1f).tourTarget("home.ring"))
        QuickActionTile("Locate", Icons.Filled.MyLocation, onClick = onLocate, modifier = Modifier.weight(1f).tourTarget("home.locate"))
        QuickActionTile("Refresh", Icons.Filled.Refresh, onClick = onRefresh, modifier = Modifier.weight(1f).tourTarget("home.refresh"))
        QuickActionTile("Focus times", Icons.Filled.Bedtime, onClick = onFocus, modifier = Modifier.weight(1f).tourTarget("home.focus"))
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val bg = if (primary) AppTheme.colors.accentFill else AppTheme.colors.card
    val labelColor = if (primary) AppTheme.colors.onAccent else MaterialTheme.colorScheme.onBackground
    val iconTint = if (primary) AppTheme.colors.gold else AppTheme.colors.accent
    // With larger text, "Focus times" wraps to two lines and the tile grows to fit
    // (a fixed 80dp clipped "times" and pushed the icon to the top).
    Column(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 80.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(1.dp, AppTheme.colors.cardBorder, RoundedCornerShape(20.dp)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint)
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 14.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
internal fun RingEditor(onRing: (message: String) -> Unit) {
    var message by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text("Ring device", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Plays a loud alarm on the child's phone and shows your message, even if the phone is on silent. They can stop it with the " +
                "volume or power button.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoTextField(
            value = message,
            onValueChange = { message = it },
            placeholder = "Message (e.g. Call me now)",
        )
        CupertinoPrimaryButton(text = "Ring now", onClick = { onRing(message) })
    }
}
