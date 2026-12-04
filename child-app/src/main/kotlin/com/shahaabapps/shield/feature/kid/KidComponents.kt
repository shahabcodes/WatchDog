package com.shahaabapps.shield.feature.kid

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.theme.Brand
import com.shahaabapps.shield.MINUTES_PER_HOUR
import com.shahaabapps.shield.enforcement.DeviceAdmin
import com.shahaabapps.shield.enforcement.EnforcementPermissions
import com.shahaabapps.shield.enforcement.ProtectionLocalStore
import kotlinx.coroutines.delay

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink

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
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) CARD else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = NAVY, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
