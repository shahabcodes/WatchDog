package com.shahaabapps.shield.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R

/** Remembers that this phone finished setup once, so later launches don't say "Setting up". */
object ShieldLaunches {
    private const val PREFS = "shield_launches"
    private const val KEY_SET_UP = "set_up"

    fun wasSetUp(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SET_UP, false)

    fun markSetUp(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SET_UP, true).apply()
    }
}

@Composable
fun LoadingScreen(modifier: Modifier = Modifier, firstRun: Boolean = true) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppLoader(size = 46.dp)
        Text(
            text = if (firstRun) str(R.string.k_setting_up_okiddo_kids) else str(R.string.k_loading),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = Spacing.md),
        )
    }
}

@Composable
fun ErrorScreen(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudOff,
            contentDescription = null,
            tint = AppTheme.colors.secondaryLabel,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = str(R.string.k_cant_connect),
            style = OkType.sheetTitle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = Spacing.md),
        )
        Text(
            text = message,
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.lg),
        )
        CupertinoPrimaryButton(text = str(R.string.k_try_again), onClick = onRetry)
    }
}
