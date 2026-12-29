package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType

/**
 * A question before something is done, as the design asks it: a sheet rising from
 * the bottom with the question as its title, one line about what will happen, the
 * action as a full-width button (red when it can't be undone, else blue) and under
 * it a soft button that leaves things as they are. A drag down, a tap outside and
 * Back all mean [onDismiss].
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelText: String = str(R.string.ui_cancel),
    destructive: Boolean = true,
) {
    OkSheetFrame(onDismiss) {
        SheetStack {
            OkSheetTitle(title)
            if (message.isNotBlank()) {
                Text(message, style = OkType.body, color = AppTheme.colors.secondaryLabel, modifier = Modifier.fillMaxWidth())
            }
            if (destructive) {
                OkDangerButton(confirmText, onConfirm)
            } else {
                CupertinoPrimaryButton(confirmText, onConfirm, big = false)
            }
            OkSoftButton(cancelText, onDismiss)
        }
    }
}

/**
 * A sheet's parts one under the other, each as wide as the sheet, 16 dp apart as
 * the design's sheet lays them out. A part with nothing in it takes no gap.
 */
@Composable
internal fun SheetStack(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = SHEET_GAP.roundToPx()
        val placed = measurables
            .map { it.measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)) }
            .filter { it.height > 0 }
        val height = placed.sumOf { it.height } + gap * (placed.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            placed.forEach {
                it.placeRelative(0, y)
                y += it.height + gap
            }
        }
    }
}

/** Between a sheet's parts: title, words, buttons. */
private val SHEET_GAP = 16.dp
