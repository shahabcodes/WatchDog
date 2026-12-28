package com.shahaabapps.watchdog.billing

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.feature.security.DeleteAccountScreen

/**
 * Shown instead of Watch Dog's tabs while there is no subscription. The parent
 * can still subscribe, restore, sign out or delete the account.
 */
@Composable
fun PaywallScreen(viewModel: PaywallViewModel) {
    val context = LocalContext.current
    val price by viewModel.price.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf(false) }

    if (deleting) {
        DeleteAccountScreen(onBack = { deleting = false })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Text("Subscribe to Okiddo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "A subscription lets you see your child's phone, change rules, answer requests and get alerts, " +
                "on all your phones and for every child.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Until then, Okiddo Kids keeps applying the rules you already set on your child's phone. Nothing is switched off.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.secondaryLabel,
        )
        CupertinoPrimaryButton(
            text = price?.let { "Subscribe · $it" } ?: "Subscribe",
            onClick = { (context as? Activity)?.let(viewModel::subscribe) },
            enabled = !busy,
        )
        Text(
            "Paid through Google Play. It renews until you cancel, which you can do at any time in Google Play.",
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
        message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.destructive)
        }
        Column(Modifier.fillMaxWidth()) {
            TextButton(onClick = { viewModel.refresh(byHand = true) }, enabled = !busy) {
                Text(if (busy) "Checking…" else "Restore purchase")
            }
            TextButton(
                onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscription.MANAGE_URL))) }
                },
            ) { Text("Manage in Google Play") }
            TextButton(onClick = viewModel::signOut) { Text("Sign out") }
            TextButton(onClick = { deleting = true }) { Text("Delete account") }
        }
    }
}
