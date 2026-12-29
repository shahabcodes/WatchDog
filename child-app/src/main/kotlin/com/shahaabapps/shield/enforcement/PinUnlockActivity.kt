package com.shahaabapps.shield.enforcement

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.common.Diag
import com.shahaabapps.core.model.PIN_MAX_LEN
import com.shahaabapps.core.model.PIN_MIN_LEN
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.CupertinoTextButton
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
        // The page's name on the pale blue header. Its arrow leaves the page as Cancel and the phone's Back do:
        // nothing is checked on the way out.
        GuardianHeader(title = str(R.string.kc2_grown_up_pin), onBack = onDone)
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
            // The digits typed so far, as dots only; the keys below feed the same PIN as the old text box did.
            PinDots(typed = pin.length)
            error?.let {
                Text(it, color = AppTheme.colors.destructive, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            PinKeys(
                onDigit = { digit ->
                    // The same limits as before: digits only, no longer than the longest PIN.
                    val next = pin + digit
                    if (next.length <= PIN_MAX_LEN && next.all { c -> c.isDigit() }) { pin = next; error = null }
                },
                onDelete = { if (pin.isNotEmpty()) { pin = pin.dropLast(1); error = null } },
            )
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

/** Under the header: everything from the top down, in the middle of the page's width. It scrolls on a short screen. */
@Composable
private fun PinUnlockBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/**
 * One dot for each digit of the shortest PIN, filled as digits are typed; a longer PIN adds dots. Never the digits.
 */
@Composable
private fun PinDots(typed: Int) {
    val on = AppTheme.colors.accent
    val off = AppTheme.colors.strongLine
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(11.dp)) {
        for (row in (0 until maxOf(PIN_MIN_LEN, typed)).chunked(PIN_MIN_LEN)) {
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                row.forEach { i -> Box(Modifier.size(12.dp).clip(CircleShape).background(if (i < typed) on else off)) }
            }
        }
    }
}

/** The page's own number keys, three across, left to right in every language: 1 to 9, then 0 and delete. */
@Composable
private fun PinKeys(onDigit: (Char) -> Unit, onDelete: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PIN_KEY_ROWS.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { key ->
                        when (key) {
                            PIN_KEY_BLANK -> Spacer(Modifier.weight(1f))
                            PIN_KEY_DELETE -> PinKey(Modifier.weight(1f), onDelete) { tint ->
                                Icon(
                                    Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = str(R.string.kv_delete),
                                    tint = tint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            else -> PinKey(Modifier.weight(1f), { onDigit(key) }) { tint ->
                                Text(key.toString(), color = tint, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One key: a white rounded box, blue while it is held down. */
@Composable
private fun PinKey(modifier: Modifier, onClick: () -> Unit, content: @Composable (tint: Color) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) AppTheme.colors.accent else AppTheme.colors.card)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content(if (pressed) AppTheme.colors.onAccent else MaterialTheme.colorScheme.onBackground)
    }
}

private const val PIN_KEY_BLANK = ' '
private const val PIN_KEY_DELETE = '<'
private val PIN_KEY_ROWS = listOf("123", "456", "789", "$PIN_KEY_BLANK" + "0" + "$PIN_KEY_DELETE").map { it.toList() }
