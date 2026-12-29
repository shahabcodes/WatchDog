package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str

/**
 * A sheet rising from the bottom that asks for something: the title at the start
 * edge, an arbitrary [content] slot (words, fields, a QR code), then the action as
 * a full-width blue button and under it a soft button that closes the sheet. The
 * design has no dialog in the middle of the screen, so this is a sheet too.
 *
 * [dismissOnOutsideTouch] false keeps it open against a tap outside, a drag down
 * and Back, as the dialog it replaces did. [icon] is no longer drawn: the design's
 * sheets start with their title.
 */
@Composable
fun AppDialog(
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") icon: ImageVector? = null,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissText: String? = str(R.string.ui_cancel),
    dismissOnOutsideTouch: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    OkSheetFrame(onDismiss, modifier, dismissible = dismissOnOutsideTouch) {
        SheetStack {
            OkSheetTitle(title)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, content = content)
            if (confirmText != null) {
                CupertinoPrimaryButton(confirmText, { onConfirm?.invoke() }, enabled = confirmEnabled, big = false)
            }
            if (dismissText != null) OkSoftButton(dismissText, onDismiss)
        }
    }
}
