package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalAirport
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.InlineSpinner
import com.shahaabapps.core.ui.components.SectionHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.MyApp

@Composable
internal fun Section(text: String) {
    SectionHeader(text = text, modifier = Modifier.padding(start = Spacing.md))
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.secondaryLabel,
        modifier = Modifier.padding(horizontal = Spacing.md),
    )
}

/**
 * Stands in for a section whose rules haven't arrived yet. Drawing it from the
 * defaults instead would tell the child a rule is off when it may be on.
 */
@Composable
internal fun SectionLoading() {
    CupertinoCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(Spacing.md).semantics(mergeDescendants = true) { },
        ) {
            InlineSpinner()
            Spacer(Modifier.width(Spacing.md))
            Text(str(R.string.k_loading), style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** [content] once [value] has loaded; until then [placeholder], a "Loading…" card unless given. */
@Composable
internal fun <T : Any> Loaded(
    value: T?,
    placeholder: @Composable () -> Unit = { SectionLoading() },
    content: @Composable (T) -> Unit,
) {
    if (value == null) placeholder() else content(value)
}

/** A switch the child can see but not move. */
@Composable
internal fun Locked(title: String, subtitle: String, on: Boolean, divider: Boolean) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        showDivider = divider,
        modifier = Modifier.semantics {
            contentDescription = str(if (on) R.string.kx_x_on_set_by_your_parent else R.string.kx_x_off_set_by_your_parent, title)
        },
        trailing = { LockedSwitch(on) },
    )
}

/**
 * The switch in its normal colours (so "on" reads as on), with every touch
 * swallowed so the child can't move it.
 */
@Composable
internal fun LockedSwitch(on: Boolean) {
    Box {
        CupertinoSwitch(checked = on, onCheckedChange = {})
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
        )
    }
}

/** One option of a parent's choice; the chosen one has a tick. */
@Composable
internal fun Choice(title: String, subtitle: String, selected: Boolean, divider: Boolean) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        showDivider = divider,
        trailing = {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = str(R.string.kx_chosen_by_your_parent), tint = AppTheme.colors.accent)
            }
        },
    )
}

@Composable
internal fun FocusRow(name: String, icon: ImageVector, w: FocusWindow, label: (String) -> String, divider: Boolean) {
    val subtitle = focusSubtitle(w, label)
    CupertinoListRow(
        title = name,
        subtitle = subtitle,
        leadingIcon = icon,
        showDivider = divider,
        modifier = Modifier.semantics { contentDescription = str(R.string.kx_x_colon_x, name, subtitle) },
        trailing = { LockedSwitch(w.enabled) },
    )
}

@Composable
internal fun AppList(apps: List<MyApp>?, empty: String) {
    if (apps == null) {
        SectionLoading()
        return
    }
    if (apps.isEmpty()) {
        Note(empty)
        return
    }
    CupertinoCard {
        apps.forEachIndexed { i, app ->
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                ) {
                    AppIcon(base64 = app.iconBase64, label = app.label, size = 36.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(app.detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                    }
                }
                if (i < apps.lastIndex) {
                    HorizontalDivider(
                        color = AppTheme.colors.separator,
                        modifier = Modifier.padding(start = Spacing.md + 36.dp + Spacing.md),
                    )
                }
            }
        }
    }
}

internal fun placeIcon(key: String?): ImageVector = when (key) {
    "home" -> Icons.Filled.Home
    "school" -> Icons.Filled.School
    "work" -> Icons.Filled.Work
    "mosque" -> Icons.Filled.Mosque
    "gym" -> Icons.Filled.FitnessCenter
    "park" -> Icons.Filled.Park
    "shop" -> Icons.Filled.ShoppingBag
    "food" -> Icons.Filled.Restaurant
    "hospital" -> Icons.Filled.LocalHospital
    "airport" -> Icons.Filled.LocalAirport
    "metro" -> Icons.Filled.DirectionsSubway
    "friends" -> Icons.Filled.Groups
    else -> Icons.Filled.Place
}
