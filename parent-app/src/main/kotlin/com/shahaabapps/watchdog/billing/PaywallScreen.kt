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
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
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
        title = str(R.string.p_subscribe_to_okiddo),
        subtitle = str(R.string.p_see_your_childs_phone_change_rules),
        onBack = null,
    ) {
        Text(
            str(R.string.p_until_then_okiddo_kids_keeps),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.fillMaxWidth(),
        )
        CupertinoPrimaryButton(
            text = price?.let { str(R.string.p_subscribe_x, it) } ?: str(R.string.p_subscribe),
            onClick = { (context as? Activity)?.let(viewModel::subscribe) },
            enabled = !busy,
        )
        Text(
            str(R.string.p_paid_through_google_play_it_renews),
            style = OkType.small,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let {
            Text(it, style = OkType.body, color = AppTheme.colors.destructive, modifier = Modifier.fillMaxWidth())
        }
        OkSoftButton(if (busy) str(R.string.p_checking) else str(
            R.string.p_restore_purchase,
        ), onClick = { viewModel.refresh(byHand = true) }, enabled = !busy)
        OkSoftButton(
            str(R.string.p_manage_in_google_play),
            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscription.MANAGE_URL))) } },
        )
        OkSoftButton(str(R.string.p_sign_out), onClick = viewModel::signOut)
        CupertinoTextButton(str(R.string.p_delete_account), onClick = { deleting = true }, destructive = true)
    }
}
