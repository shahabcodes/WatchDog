package com.shahaabapps.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AccentPalette
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ThemeMode

/** The appearance + accent controls, shared by both apps' settings screens. */
// palette and onPaletteChange stay so both apps' call sites are unchanged; no accent picker is shown.
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettingsSection(
    mode: ThemeMode,
    palette: AccentPalette,
    onModeChange: (ThemeMode) -> Unit,
    onPaletteChange: (AccentPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        // The same header, at the same indent, as every other settings section:
        // SectionHeader brings its own padding, so callers add none.
        SectionHeader(text = str(R.string.ui_appearance))
        // The choice sits in a white card like the other settings, with what "System" means under it.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(AppTheme.colors.card)
                .padding(12.dp),
        ) {
            SegmentedControl(
                options = ThemeMode.entries,
                selected = mode,
                label = ::themeName,
                onSelect = onModeChange,
            )
            Text(
                str(R.string.ui_system_follows_the_phones_light_or),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp),
            )
        }
    }
}

/** "System", "Light", "Dark" in the app's language. */
private fun themeName(mode: ThemeMode): String = str(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.ui_theme_system
        ThemeMode.LIGHT -> R.string.ui_theme_light
        ThemeMode.DARK -> R.string.ui_theme_dark
    },
)

@Composable
private fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.soft)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(
                if (isSelected) AppTheme.colors.card else Color.Transparent,
                label = "segbg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(15.dp))
                    .background(bg)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) }
                    .heightIn(min = 44.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        AppTheme.colors.secondaryLabel
                    },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
