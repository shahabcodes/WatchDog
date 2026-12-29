package com.shahaabapps.shield.enforcement

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
import com.shahaabapps.core.ui.components.CupertinoTextField
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.SystemBarIcons
import com.shahaabapps.shield.ui.isAppDark
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Asks for the parent's removal PIN; on success, allows Shield removal for a short window. */
@AndroidEntryPoint
class PinUnlockActivity : ComponentActivity() {
    // The language chosen in Settings, and its reading direction; nothing else about the screen changes.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppText.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                SystemBarIcons(lightBackground = !isAppDark)
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PinUnlockScreen(onDone = { finish() })
                }
            }
        }
    }
}

@Composable
private fun PinUnlockScreen(
    onDone: () -> Unit,
    viewModel: ProtectionStatusViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        // The page's name on the pale blue header; leaving is still the Cancel under the button.
        GuardianHeader(title = str(R.string.kc2_grown_up_pin))
        PinUnlockBody {
            Text(
                str(R.string.kc2_a_grown_up_types_the_pin_here),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp),
                textAlign = TextAlign.Center,
            )
            Text(
                str(R.string.kc2_then_this_app_can_be_removed),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
            CupertinoTextField(
                value = pin,
                onValueChange = { if (it.length <= PIN_MAX_LEN && it.all { c -> c.isDigit() }) { pin = it; error = null } },
                placeholder = str(R.string.kw_x_to_y_digit_pin, PIN_MIN_LEN, PIN_MAX_LEN),
                keyboardType = KeyboardType.NumberPassword,
                isPassword = true,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let {
                Text(it, color = AppTheme.colors.destructive, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            CupertinoPrimaryButton(
                text = str(R.string.ks_allow_removal),
                enabled = pin.length in PIN_MIN_LEN..PIN_MAX_LEN && !checking,
                onClick = {
                    // Checked on the server (the hash is out of this phone's reach),
                    // with a lockout after repeated wrong PINs.
                    checking = true
                    scope.launch {
                        val problem = viewModel.verifyPin(pin)
                        checking = false
                        Diag.info("pin", if (problem == null) "removal PIN accepted: uninstall window open" else "removal PIN refused")
                        if (problem == null) {
                            ProtectionLocalStore.unlock(context)
                            DeviceAdmin.remove(context)
                            onDone()
                        } else {
                            error = problem
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            CupertinoTextButton(text = str(R.string.k_cancel), onClick = onDone)
        }
    }
}

/** Under the header: everything from the top down, in the middle of the page's width. */
@Composable
private fun PinUnlockBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
