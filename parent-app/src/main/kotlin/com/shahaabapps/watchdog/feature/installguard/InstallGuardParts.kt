package com.shahaabapps.watchdog.feature.installguard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/**
 * A single row rendered on the themed card colour so consecutive lazy items read
 * as one continuous card, with the top/bottom items rounded.
 */
@Composable
internal fun RowCard(
    modifier: Modifier = Modifier,
    top: Boolean = false,
    bottom: Boolean = false,
    horizontal: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(
        topStart = if (top) 26.dp else 0.dp,
        topEnd = if (top) 26.dp else 0.dp,
        bottomStart = if (bottom) 26.dp else 0.dp,
        bottomEnd = if (bottom) 26.dp else 0.dp,
    )
    Column(
        modifier = modifier
            .padding(horizontal = if (horizontal) Spacing.lg else 0.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(AppTheme.colors.card),
    ) { content() }
}

/** A horizontally scrollable row of single-select sort pills. */
@Composable
internal fun SortPills(selected: AppSort, onSelect: (AppSort) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AppSort.entries.forEach { sort ->
            Pill(text = sort.label, selected = sort == selected, onClick = { onSelect(sort) })
        }
    }
}

/** A rounded, tappable filter chip that fills in when selected. */
@Composable
internal fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) AppTheme.colors.accent else AppTheme.colors.card,
        label = "pillBg",
    )
    val fg by animateColorAsState(
        if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        label = "pillFg",
    )
    val border by animateColorAsState(
        if (selected) AppTheme.colors.accent else AppTheme.colors.separator,
        label = "pillBorder",
    )
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = fg,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    )
}

/** A rounded, icon-led search bar with a clear button. */
@Composable
internal fun SearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        placeholder = { Text(str(R.string.px_name_or_package), color = AppTheme.colors.secondaryLabel) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = str(R.string.p_clear), tint = AppTheme.colors.secondaryLabel)
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedBorderColor = AppTheme.colors.accent,
            // The design's search box is a plain card: an edge only while it is typed in.
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

/** An app row: launcher icon, name + package, and a toggle. */
@Composable
internal fun AppToggleRow(
    icon: String?,
    label: String,
    sub: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = Spacing.md, vertical = 10.dp),
    ) {
        AppIcon(base64 = icon, label = label, size = 44.dp)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                label,
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub != null) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        CupertinoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** "Block apps from outside the Play Store on Leo's phone": plain words, and whose phone. */
internal fun guardTitle(childName: String?): String =
    str(R.string.p_block_apps_from_outside_the_play) +
        (childName?.trim()?.ifBlank { null }?.let { str(R.string.p_x_s_phone, it) } ?: str(R.string.p_your_childs_phone))

/**
 * A settings row that is one switch: tapping anywhere toggles it, and the title
 * is the switch's name for TalkBack. The title wraps instead of being cut off.
 */
@Composable
internal fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = Spacing.rowMinHeight)
            .padding(horizontal = Spacing.md, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.secondaryLabel)
        }
        // TalkBack reads the row (title, state); the switch isn't a second, unnamed stop.
        CupertinoSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.clearAndSetSemantics {})
    }
}
