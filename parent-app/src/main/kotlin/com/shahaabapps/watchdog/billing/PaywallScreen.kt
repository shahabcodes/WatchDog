package com.shahaabapps.watchdog.billing

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.OkSkyPage
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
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

    OkSkyPage(
        title = "Subscribe to Okiddo",
        subtitle = "See your child's phone, change rules, answer asks and get alerts, on all your phones and for every child.",
        onBack = null,
    ) {
        Text(
            "Until then, Okiddo Kids keeps applying the rules you already set on your child's phone. Nothing is switched off.",
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.fillMaxWidth(),
        )
        CupertinoPrimaryButton(
            text = price?.let { "Subscribe \u00b7 $it" } ?: "Subscribe",
            onClick = { (context as? Activity)?.let(viewModel::subscribe) },
            enabled = !busy,
        )
        Text(
            "Paid through Google Play. It renews until you cancel, which you can do at any time in Google Play.",
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let {
            Text(it, style = OkType.body, color = AppTheme.colors.destructive, modifier = Modifier.fillMaxWidth())
        }
        OkSoftButton(if (busy) "Checking\u2026" else "Restore purchase", onClick = { viewModel.refresh(byHand = true) }, enabled = !busy)
        OkSoftButton(
            "Manage in Google Play",
            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscription.MANAGE_URL))) } },
        )
        OkSoftButton("Sign out", onClick = viewModel::signOut)
        CupertinoTextButton("Delete account", onClick = { deleting = true }, destructive = true)
    }
}
