package com.shahaabapps.shield.enforcement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.Disclosures
import com.shahaabapps.shield.R
import com.shahaabapps.shield.rememberDisclosureGate

/**
 * The special-access permissions the enforcement engine needs, as rows of the
 * setup list: re-checked each time the screen resumes (e.g. after returning
 * from system settings).
 */
@Composable
fun rememberBlockingSetupItems(): List<SetupItem> {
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

    return listOf(
        permissionItem(
            title = str(R.string.kq_screen_time),
            reason = str(R.string.ks_usage_access),
            granted = usageGranted,
            kind = Disclosures.Kind.USAGE,
            onEnable = {
                ask(Disclosures.Kind.USAGE) { context.startActivity(EnforcementPermissions.usageAccessIntent()) }
            },
        ),
        permissionItem(
            title = str(R.string.kq_closing_apps),
            reason = str(R.string.ks_accessibility),
            granted = accessibilityGranted,
            kind = Disclosures.Kind.ACCESSIBILITY,
            onEnable = {
                ask(Disclosures.Kind.ACCESSIBILITY) {
                    context.startActivity(EnforcementPermissions.accessibilityIntent())
                }
            },
        ),
    )
}

/** "Turn on" while it is off; once on, "Why" re-reads the disclosure that was agreed to. */
private fun permissionItem(title: String, reason: String, granted: Boolean, kind: Disclosures.Kind, onEnable: () -> Unit) =
    SetupItem(
        title = title,
        reason = reason,
        on = granted,
        action = if (granted) null else SetupAction(str(R.string.ks_turn_on), onEnable),
        why = SetupWhy(kind.title, kind.body),
    )
