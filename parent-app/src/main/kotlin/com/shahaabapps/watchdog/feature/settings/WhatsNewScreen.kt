package com.shahaabapps.watchdog.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.Changelog
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.ui.AnimationCredits

/**
 * "What's new": what changed, newest first, one line each with its version on a small chip.
 * The map and animation credits, which used to sit in Settings' About card, are at its foot.
 */
@Composable
internal fun WhatsNewScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(com.shahaabapps.core.ui.R.string.ui_whats_new), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Changelog.entries.forEach { note ->
                note.highlights.forEach { line -> ChangeRow(note.version, withCurrentAppNames(line)) }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Text(
                    str(com.shahaabapps.core.ui.R.string.ui_maps_openfreemap_openstreetmap),
                    style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
                    color = AppTheme.colors.secondaryLabel,
                )
                AnimationCredits()
            }
        }
    }
}

/** One change: the version it came in, on a chip, then what changed. */
@Composable
private fun ChangeRow(version: String, line: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
    ) {
        Text(
            version,
            style = OkType.small.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.clip(VERSION_CHIP).background(AppTheme.colors.soft).padding(horizontal = 10.dp, vertical = 7.dp),
        )
        Text(line, style = OkType.body, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
    }
}

private val VERSION_CHIP = RoundedCornerShape(11.dp)
