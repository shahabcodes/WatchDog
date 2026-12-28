package com.shahaabapps.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing

/**
 * An About section for the Settings screen: app name, tagline, the installed
 * version (read at runtime), and an in-app release history ([Changelog]).
 */
@Composable
fun AboutSection(
    appName: String,
    tagline: String,
    modifier: Modifier = Modifier,
    /** Extra credit lines under the map credit (e.g. the app's animations). */
    credits: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val versionLabel = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = PackageInfoCompat.getLongVersionCode(info)
            str(R.string.ui_version_x_x, info.versionName, code)
        }.getOrDefault(str(R.string.ui_version))
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader(text = str(R.string.ui_about))
        CupertinoCard {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(appName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.secondaryLabel,
                )
                Text(
                    versionLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.accent,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    str(R.string.ui_maps_openfreemap_openstreetmap),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.secondaryLabel,
                    modifier = Modifier.padding(top = 4.dp),
                )
                credits?.invoke()
            }
        }

        // The list is long: it stays folded under one row until it is asked for.
        var open by rememberSaveable { mutableStateOf(false) }
        CupertinoCard(onClick = { open = !open }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(str(R.string.ui_whats_new), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (open) str(R.string.ui_tap_to_fold_away) else str(R.string.ui_what_changed_in_each_version),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.secondaryLabel,
                    )
                }
                Icon(
                    if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (open) str(R.string.ui_shown) else str(R.string.ui_hidden),
                    tint = AppTheme.colors.secondaryLabel,
                )
            }
        }
        if (open) {
            CupertinoCard {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Changelog.entries.forEach { note ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                str(R.string.ui_version_x, note.version),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            note.highlights.forEach { line ->
                                Row {
                                    Text(
                                        "•  ",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppTheme.colors.secondaryLabel,
                                    )
                                    Text(
                                        line,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AppTheme.colors.secondaryLabel,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
