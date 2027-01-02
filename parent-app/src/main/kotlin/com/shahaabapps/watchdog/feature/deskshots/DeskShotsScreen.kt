package com.shahaabapps.watchdog.feature.deskshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.deskshots.DeskShotsConfig
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.CupertinoListSection
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.R

/**
 * Turns a computer's regular screenshots on or off and sets how often they are taken. Reached from a
 * computer's page on Family; desktop/laptop only, since only the Windows child takes these.
 */
@Composable
fun DeskShotsScreen(
    onBack: () -> Unit,
    viewModel: DeskShotsViewModel = hiltViewModel(),
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.ds_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CupertinoListSection(footer = str(R.string.ds_footer)) {
                CupertinoListRow(
                    title = str(R.string.ds_toggle),
                    leadingIcon = OkIcons.Camera,
                    showDivider = false,
                    trailing = {
                        CupertinoSwitch(checked = config.on, onCheckedChange = viewModel::setOn)
                    },
                )
            }
            if (config.on) {
                CupertinoListSection(header = str(R.string.ds_how_often)) {
                    DeskShotsConfig.CHOICES.forEachIndexed { index, minutes ->
                        CupertinoListRow(
                            title = str(R.string.ds_minutes_short, minutes),
                            showDivider = index < DeskShotsConfig.CHOICES.lastIndex,
                            onClick = { viewModel.setEveryMinutes(minutes) },
                            trailing = {
                                if (config.everyMinutes == minutes) {
                                    Icon(
                                        OkIcons.Check,
                                        contentDescription = null,
                                        tint = AppTheme.colors.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
