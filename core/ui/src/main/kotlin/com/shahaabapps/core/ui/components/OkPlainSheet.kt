package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable

/**
 * The design's sheet with no title of its own: the handle, then [content], which starts with
 * its own heading (an app's tile beside what is true of it). Closed by a drag, a tap outside or Back.
 */
@Composable
fun OkPlainSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    OkSheetFrame(onDismiss, content = content)
}
