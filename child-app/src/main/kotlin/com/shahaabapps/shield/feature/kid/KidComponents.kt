package com.shahaabapps.shield.feature.kid

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.theme.Brand
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.enforcement.DeviceAdmin
import com.shahaabapps.shield.enforcement.EnforcementPermissions
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import kotlinx.coroutines.delay

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val NAVY: Color @Composable get() = kidColors.ink
private val SEGMENT: Color @Composable get() = kidColors.segment

private val SEG_FONT = 14.sp
private val SEG_MIN_FONT = 10.sp
private const val SEG_SHRINK = 0.92f

/** The child's avatar colours: the same as in Watch Dog, seeded by the kid key. */
internal fun avatarBrush(child: ChildAccount) =
    Brush.linearGradient(Brand.avatarColors(child.kidKey))

/** What Shield needs that's still off on this phone, rechecked while shown. */
internal class SetupStatus(val missing: List<String>) {
    val complete get() = missing.isEmpty()
}

@Composable
internal fun rememberSetupStatus(): SetupStatus {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tick++
        }
    }
    return remember(tick) {
        buildList {
            if (!EnforcementPermissions.isAccessibilityEnabled(context)) add("app blocking")
            if (!EnforcementPermissions.hasUsageAccess(context)) add("screen time")
            val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!loc) add("location")
            // The parent turned uninstall protection on, but Shield isn't an admin yet.
            if (ProtectionLocalStore.isBlocked(context) &&
                !DeviceAdmin.isActive(context)
            ) add("uninstall protection")
        }.let(::SetupStatus)
    }
}

@Composable
internal fun KidSeg(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // At large font a label like "Supervised" no longer fits a third of the row:
    // shrink it until it does rather than cut its last letter.
    var size by remember(label) { mutableStateOf(SEG_FONT) }
    var fitted by remember(label) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) SEGMENT else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = NAVY,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { layout ->
                if (layout.didOverflowWidth && size.value > SEG_MIN_FONT.value) {
                    size = (size.value * SEG_SHRINK).sp
                } else {
                    fitted = true
                }
            },
            modifier = Modifier.drawWithContent { if (fitted) drawContent() },
        )
    }
}

/** Shown in place of a number that hasn't loaded yet (never "0", which reads as a real count). */
internal const val NOT_LOADED = "—"

/** A card saying its content is still loading, where an empty state would be a wrong answer. */
@Composable
internal fun KidLoadingCard(label: String) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(kidColors.card),
        contentAlignment = Alignment.Center,
    ) {
        LoadingView(label = label)
    }
}

internal fun formatDur(min: Int): String {
    val h = min / MINUTES_PER_HOUR
    val m = min % MINUTES_PER_HOUR
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
