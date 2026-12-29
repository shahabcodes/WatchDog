package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AccentPalette
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ThemeMode

/** The appearance + accent controls, shared by both apps' settings screens. */
// palette and onPaletteChange stay so both apps' call sites are unchanged; no accent picker is shown.
@Suppress("UNUSED_PARAMETER")
@Composable
fun ThemeSettingsSection(
    mode: ThemeMode,
    palette: AccentPalette,
    onModeChange: (ThemeMode) -> Unit,
    onPaletteChange: (AccentPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(text = str(R.string.ui_appearance))
        // The design puts the choice straight on the page, under its heading: no card round it.
        CupertinoSegmentedControl(
            options = ThemeMode.entries.map { themeName(it) },
            selectedIndex = ThemeMode.entries.indexOf(mode),
            onSelect = { onModeChange(ThemeMode.entries[it]) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            str(R.string.ui_system_follows_the_phones_light_or),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
        )
    }
}

/** "System", "Light", "Dark" in the app's language. */
fun themeName(mode: ThemeMode): String = str(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.ui_theme_system
        ThemeMode.LIGHT -> R.string.ui_theme_light
        ThemeMode.DARK -> R.string.ui_theme_dark
    },
)
