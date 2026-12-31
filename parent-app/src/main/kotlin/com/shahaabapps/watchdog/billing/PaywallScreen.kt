package com.shahaabapps.watchdog.billing

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.authSky
import com.shahaabapps.watchdog.feature.guide.NavyStatusBar
import com.shahaabapps.watchdog.feature.security.DeleteAccountScreen

/**
 * Shown instead of Watch Dog's tabs while there is no subscription. The parent
 * can still subscribe, restore, sign out or delete the account.
 */
@OptIn(ExperimentalLayoutApi::class)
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

    NavyStatusBar()
    Column(Modifier.fillMaxSize().authSky(AppTheme.colors.dark)) {
        // The family on the sky: one in the middle, in front of the two beside them.
        Box(Modifier.fillMaxWidth().weight(1f).statusBarsPadding().clipToBounds()) {
            Figure(ChildCharacter.LEO.picture, wide = 158.dp, across = (-99).dp, down = 6.dp)
            Figure(ChildCharacter.EMMA.picture, wide = 158.dp, across = 99.dp, down = 6.dp)
            Figure(com.shahaabapps.core.ui.R.drawable.ok_grownup_nadia, wide = 188.dp, across = 0.dp, down = 0.dp)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(AppTheme.colors.groupedBackground)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 22.dp),
        ) {
            Text(
                str(R.string.p_subscribe_to_okiddo),
                style = OkType.pageTitle.copy(fontSize = 32.sp, lineHeight = 35.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.px_see_your_childrens_phones),
                style = OkType.body.copy(fontSize = 16.5.sp),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppTheme.colors.soft)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Icon(OkIcons.Shield, contentDescription = null, tint = SHIELD_GREEN, modifier = Modifier.padding(3.dp).size(26.dp))
                Text(
                    str(R.string.px_until_then_okiddo_kids_keeps),
                    style = OkType.body.copy(fontSize = 15.sp, lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }
            CupertinoPrimaryButton(
                text = price?.let { str(R.string.p_subscribe_x, it) } ?: str(R.string.p_subscribe),
                onClick = { (context as? Activity)?.let(viewModel::subscribe) },
                enabled = !busy,
            )
            Text(
                str(R.string.px_paid_through_google_play),
                style = OkType.small,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            message?.let {
                Text(it, style = OkType.body, color = AppTheme.colors.destructive, modifier = Modifier.fillMaxWidth())
            }
            FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                PaywallLink(if (busy) str(R.string.p_checking) else str(R.string.px_pay_restore), enabled = !busy) {
                    viewModel.refresh(byHand = true)
                }
                PaywallLink(str(R.string.px_pay_manage)) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Subscription.MANAGE_URL))) }
                }
                PaywallLink(str(R.string.p_sign_out), onClick = viewModel::signOut)
                PaywallLink(str(R.string.p_delete_account)) { deleting = true }
            }
        }
    }
}

/** One of the family standing on the sky: [across] from the middle, [down] past its bottom edge. */
@Composable
private fun BoxScope.Figure(@DrawableRes picture: Int, wide: Dp, across: Dp, down: Dp) {
    Image(
        painter = painterResource(picture),
        contentDescription = null,
        modifier = Modifier.align(Alignment.BottomCenter).offset(x = across, y = down).size(wide),
    )
}

/** A small link in the row under the button: "Restore", "Manage", "Sign out". At least 48 dp to tap. */
@Composable
private fun PaywallLink(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Text(text, style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold), color = AppTheme.colors.accent)
    }
}

private val SHIELD_GREEN = Color(0xFF0C8F72)
