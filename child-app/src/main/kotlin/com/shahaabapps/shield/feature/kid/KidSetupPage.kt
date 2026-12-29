package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.status.SetupList

/** Protection setup on a page of its own. "Done" and Back only leave: nothing is marked done. */
@Composable
internal fun KidSetupPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        // The header stays put: only the list under it scrolls, so nothing slides under the status bar.
        GuardianHeader(title = str(R.string.kp_setup), onBack = onBack)
        SetupList(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            onDone = onBack,
        )
    }
}
