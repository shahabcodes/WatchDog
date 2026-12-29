package com.shahaabapps.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes

/** The installed version's name, such as "0.1.409"; null if the phone will not say. */
@Composable
fun appVersionName(): String? {
    val context = LocalContext.current
    return remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
}

/**
 * The end of the Settings page, as the design draws it: a "What's new" row with the
 * installed version under it, and one small centred line with the app's name, its
 * version and the map credit.
 *
 * With [onWhatsNew] the row opens the caller's own "What's new" page (fill it with
 * [WhatsNewList]). Without it the list opens under the row, so it can still be read.
 * With [showRow] false only the centred line is drawn, for a page that has the row
 * in a card of its own. [tagline] is no longer drawn: the design has none.
 */
@Composable
fun AboutSection(
    appName: String,
    @Suppress("UNUSED_PARAMETER") tagline: String,
    modifier: Modifier = Modifier,
    /** Extra credit lines under the map credit (e.g. the app's animations). */
    credits: (@Composable () -> Unit)? = null,
    onWhatsNew: (() -> Unit)? = null,
    showRow: Boolean = true,
) {
    val version = appVersionName()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (showRow) {
            var open by rememberSaveable { mutableStateOf(false) }
            Column(Modifier.fillMaxWidth().clip(Shapes.listCard).background(AppTheme.colors.card).padding(vertical = 6.dp)) {
                CupertinoListRow(
                    title = str(R.string.ui_whats_new),
                    subtitle = if (version != null) str(R.string.ui_version_x, version) else str(R.string.ui_version),
                    leadingIcon = OkIcons.Gift,
                    showDivider = false,
                    onClick = onWhatsNew ?: { open = !open },
                )
            }
            if (open && onWhatsNew == null) WhatsNewList()
        }
        AboutLine(appName, credits = credits)
    }
}

/** The small centred line under Settings: "Okiddo 0.1.409. Maps © OpenFreeMap · OpenStreetMap contributors". */
@Composable
fun AboutLine(appName: String, modifier: Modifier = Modifier, credits: (@Composable () -> Unit)? = null) {
    val version = appVersionName()
    val name = if (version != null) "$appName $version" else appName
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$name. ${str(R.string.ui_maps_openfreemap_openstreetmap)}",
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        credits?.invoke()
    }
}

/**
 * The "What's new" page's list: for each version its number on a soft chip, then
 * what changed, one line under the other. Put it in a scrolling page.
 */
@Composable
fun WhatsNewList(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Changelog.entries.forEach { note ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
            ) {
                OkVersionChip(note.version)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    note.highlights.forEach { line ->
                        Text(line, style = OkType.body, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
}
