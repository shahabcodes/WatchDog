package com.shahaabapps.watchdog.feature.kids

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.icons.Computer
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.icons.Tablet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

// What a child's device is called where the app speaks about it: a tablet is a tablet once the
// device has said so. A device that has not said keeps the words used before ("phone").

/** What the device a child's page shows is; null when it has not said. Set by the shell. */
val LocalDeviceKind = staticCompositionLocalOf<DeviceKind?> { null }

/** What [phone] last said it is, else what its model must be; null when neither tells. */
internal fun kindOf(phone: ChildAccount?): DeviceKind? = phone?.device?.let { it.permissions?.deviceKind ?: kindOfModel(it.model) }

/** "phone", "tablet" or "computer", inside a sentence. */
internal fun deviceWord(kind: DeviceKind?): String = when (kind) {
    DeviceKind.TABLET -> str(R.string.pr5_word_tablet)
    DeviceKind.COMPUTER -> str(R.string.pw_word_computer)
    else -> str(R.string.pr5_word_phone)
}

/** Whether the device a page shows is a computer: what only a phone has is left out then. */
internal val onComputer: Boolean
    @Composable @ReadOnlyComposable get() = LocalDeviceKind.current == DeviceKind.COMPUTER

/** The mark drawn for a device: a tablet's or a computer's when it said it is one, else a phone's. */
internal fun deviceIcon(kind: DeviceKind?): ImageVector = when (kind) {
    DeviceKind.TABLET -> OkIcons.Tablet
    DeviceKind.COMPUTER -> OkIcons.Computer
    else -> OkIcons.Phone
}

/**
 * A device inside a sentence ("Ring Leo's tablet"): its kind in small letters when [label] is the
 * kind's own name ("Tablet"), else [label] as it is (a model name, "Pixel 7a").
 */
internal fun deviceInWords(label: String, kind: DeviceKind?): String =
    if (kind != null && label == deviceKindName(kind)) deviceWord(kind) else label

/** The device a switch shows, inside a sentence. */
internal fun DeviceChoice.inWords(): String = deviceInWords(label, kind)
