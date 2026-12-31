package com.shahaabapps.watchdog.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.AppLock
import com.shahaabapps.watchdog.ui.hasScreenLock
import com.shahaabapps.watchdog.ui.rememberPhoneCheck

/**
 * "Lock Okiddo": the phone is asked before the switch moves, both ways. Turning it on proves the lock
 * opens for this person; turning it off is not for somebody who found Okiddo open.
 */
@Composable
internal fun AppLockRow(uid: String) {
    val context = LocalContext.current
    val on by rememberUpdatedState(AppLock.isOnFor(uid))
    val ask = rememberPhoneCheck(str(if (on) R.string.al_turn_off_the_lock else R.string.al_lock_okiddo)) { yes ->
        if (yes) {
            AppLock.choose(context, uid, !on)
            OkToasts.show(str(if (AppLock.isOnFor(uid)) R.string.al_lock_is_on else R.string.al_lock_is_off))
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch) {
                // Without a screen lock on the phone there is nothing to ask for.
                if (hasScreenLock(context)) ask() else OkToasts.show(str(R.string.al_set_a_screen_lock_first))
            }
            .padding(vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(str(R.string.al_lock_okiddo), style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
            Text(str(R.string.al_asks_when_opened), style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        // TalkBack reads the row; the switch isn't a second, unnamed stop.
        CupertinoSwitch(checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics {})
    }
}
