package com.shahaabapps.shield.enforcement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.StatusChip
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.Disclosures
import com.shahaabapps.shield.rememberDisclosureGate
import com.shahaabapps.shield.ui.SetupActionButton
import com.shahaabapps.shield.ui.SetupRow

/**
 * Shows the special-access permissions the enforcement engine needs, re-checking
 * each time the screen resumes (e.g. after returning from system settings).
 */
@Composable
fun EnforcementSetupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ask = rememberDisclosureGate()
    var usageGranted by remember { mutableStateOf(EnforcementPermissions.hasUsageAccess(context)) }
    var accessibilityGranted by remember {
        mutableStateOf(EnforcementPermissions.isAccessibilityEnabled(context))
    }

    LifecycleResumeEffect(Unit) {
        usageGranted = EnforcementPermissions.hasUsageAccess(context)
        accessibilityGranted = EnforcementPermissions.isAccessibilityEnabled(context)
        onPauseOrDispose { }
    }

    CupertinoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (usageGranted && accessibilityGranted) {
                Text("App blocking and screen time", style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.secondaryLabel)
                StatusChip(text = "Active", color = AppTheme.colors.success)
            } else {
                Text(
                    text = "Finish setup",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Turn these on so your parent's rules can work on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )

                PermissionRow(
                    title = "Usage access",
                    granted = usageGranted,
                    onEnable = {
                        ask(Disclosures.Kind.USAGE) { context.startActivity(EnforcementPermissions.usageAccessIntent()) }
                    },
                )
                PermissionRow(
                    title = "Accessibility (Okiddo Kids)",
                    granted = accessibilityGranted,
                    onEnable = {
                        ask(Disclosures.Kind.ACCESSIBILITY) {
                            context.startActivity(EnforcementPermissions.accessibilityIntent())
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onEnable: () -> Unit) {
    SetupRow(
        title = title,
        trailing = {
            if (granted) {
                StatusChip(text = "Granted", color = AppTheme.colors.success)
            } else {
                SetupActionButton("Turn on", onClick = onEnable)
            }
        },
        leadingIcon = if (granted) Icons.Filled.CheckCircle else null,
    )
}
