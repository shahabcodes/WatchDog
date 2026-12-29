package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R

/** The name of a part of a place sheet: "Size", "Icon". */
@Composable
private fun PartLabel(text: String) {
    Text(
        text,
        style = OkType.sheetTitle.copy(fontSize = 20.sp, lineHeight = 25.sp),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
}

/** "Size": the radius in big figures, "from the middle" beside it, and the wide bar that sets it. */
@Composable
internal fun SizePicker(radius: Float, onChange: (Float) -> Unit) {
    Column {
        PartLabel(str(R.string.pe_size))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            // The bar says the size itself, in whole words.
            modifier = Modifier.padding(top = Spacing.sm).clearAndSetSemantics { },
        ) {
            Text(
                str(R.string.pe_x_m, radius.toInt()),
                style = OkType.headline.copy(fontSize = 30.sp, lineHeight = 34.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                str(R.string.pe_from_the_middle),
                style = OkType.small.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.alignByBaseline(),
            )
        }
        SizeBar(radius, onChange)
    }
}

/**
 * The prototype's wide bar: a pale track with eight parts, filled in blue up to
 * the size, with a white grip at the fill's end. Tap or drag along it.
 */
@Composable
private fun SizeBar(radius: Float, onChange: (Float) -> Unit) {
    val dark = AppTheme.colors.dark
    val track = if (dark) AppTheme.colors.soft else BAR_TRACK
    val fill = if (dark) BAR_FILL_DARK else BAR_FILL
    val spoken = radiusDescription(radius)
    val change by rememberUpdatedState(onChange)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Where along the bar a touch at [x] falls, as a size.
    fun sizeAt(x: Float, width: Int): Float {
        val along = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
        return ((if (rtl) 1f - along else along) * MAX_RADIUS).coerceIn(MIN_RADIUS, MAX_RADIUS)
    }
    Canvas(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .height(62.dp)
            .clip(BAR_SHAPE)
            .background(track)
            .semantics {
                stateDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo(radius, MIN_RADIUS..MAX_RADIUS)
                setProgress { value -> change(value.coerceIn(MIN_RADIUS, MAX_RADIUS)); true }
            }
            .pointerInput(rtl) { detectTapGestures { change(sizeAt(it.x, size.width)) } }
            .pointerInput(rtl) { detectHorizontalDragGestures { touch, _ -> change(sizeAt(touch.position.x, size.width)) } },
    ) {
        for (part in 1 until BAR_PARTS) {
            val x = size.width * part / BAR_PARTS
            drawRect(BAR_TICK, topLeft = Offset(x - 2.dp.toPx(), 0f), size = Size(2.dp.toPx(), size.height))
        }
        val filled = (radius / MAX_RADIUS * size.width).coerceIn(30.dp.toPx(), size.width)
        val left = if (rtl) size.width - filled else 0f
        drawRoundRect(
            Brush.horizontalGradient(if (rtl) fill.reversed() else fill, startX = left, endX = left + filled),
            topLeft = Offset(left, 0f),
            size = Size(filled, size.height),
            cornerRadius = CornerRadius(22.dp.toPx()),
        )
        val grip = Size(7.dp.toPx(), 30.dp.toPx())
        val gripX = if (rtl) left + 10.dp.toPx() else left + filled - 10.dp.toPx() - grip.width
        drawRoundRect(Color.White, Offset(gripX, (size.height - grip.height) / 2f), grip, CornerRadius(4.dp.toPx()))
    }
}

private val BAR_SHAPE = RoundedCornerShape(22.dp)
private val BAR_TRACK = Color(0xFFE3EAF5)
private val BAR_TICK = Color(0x1A14213D)
private val BAR_FILL = listOf(Color(0xFF8FC0FF), Color(0xFF4F95FF))
private val BAR_FILL_DARK = listOf(Color(0xFF2B57AE), Color(0xFF3F7DF4))
private const val BAR_PARTS = 8
private const val MIN_RADIUS = 50f
private const val MAX_RADIUS = 1000f

/** "Icon": the place types in a row that scrolls sideways, the chosen one ringed in blue. */
@Composable
internal fun IconPicker(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PartLabel(str(R.string.pe_icon))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The same types and order as the + menu; each icon is read out by its name.
            PlaceIcons.options.forEach { (key, vector) ->
                val isSelected = key == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(ICON_CHIP)
                        .background(AppTheme.colors.soft)
                        .then(if (isSelected) Modifier.border(3.dp, AppTheme.colors.accent, ICON_CHIP) else Modifier)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(key) }),
                ) {
                    Icon(
                        vector,
                        contentDescription = PlaceIcons.nameFor(key),
                        tint = if (isSelected) AppTheme.colors.accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

private val ICON_CHIP = RoundedCornerShape(16.dp)

/** The two alerts of a place, each a switch with how long it waits under it. */
@Composable
internal fun AlertToggles(
    enter: Boolean,
    exit: Boolean,
    onEnter: (Boolean) -> Unit,
    onExit: (Boolean) -> Unit,
    childName: String?,
) {
    CupertinoCard {
        Column {
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = true),
                subtitle = str(R.string.pe_after_3_minutes_inside),
                checked = enter,
                onChange = onEnter,
                icon = OkIcons.Arrive,
                showDivider = true,
            )
            AlertToggleRow(
                title = alertToggleTitle(childName, arrive = false),
                subtitle = str(R.string.pe_after_2_minutes_outside),
                checked = exit,
                onChange = onExit,
                icon = OkIcons.Leave,
                showDivider = false,
            )
        }
    }
}

/** A whole-row switch: the row toggles, and is read out as one switch with its state. */
@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    icon: ImageVector,
    showDivider: Boolean,
) {
    CupertinoListRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = icon,
        showDivider = showDivider,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        trailing = {
            CupertinoSwitch(
                checked = checked,
                onCheckedChange = onChange,
                modifier = Modifier.clearAndSetSemantics { },
            )
        },
    )
}
