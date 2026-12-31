package com.shahaabapps.shield.feature.rules

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.AppRule
import com.shahaabapps.core.model.ChildLocks
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidNote
import com.shahaabapps.shield.feature.kid.MyAppsState
import com.shahaabapps.shield.feature.kid.MyAppsViewModel
import com.shahaabapps.shield.ui.popPage
import com.shahaabapps.shield.ui.pushPage
import com.shahaabapps.shield.ui.stillPages

/** A page opened over another is drawn above it while the two change places. */
internal const val OWN_PAGE_OVER = 1f
internal const val OWN_PAGE_UNDER = 0f

/** Every rule on this phone, to read: nothing on it can be changed, and a rule can only be added. */
@Composable
fun RulesScreen(
    onBack: () -> Unit,
    viewModel: RulesViewModel = hiltViewModel(),
    appsViewModel: MyAppsViewModel = hiltViewModel(),
    locksViewModel: PhoneLocksViewModel = hiltViewModel(),
    ruledAppsViewModel: RuledAppsViewModel = hiltViewModel(),
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    // Kept here, so the page is where it was when the child comes back to it.
    val scroll = rememberScrollState()
    val still = rememberReducedMotion()
    AnimatedContent(
        targetState = adding,
        transitionSpec = {
            when {
                still -> stillPages()
                targetState -> pushPage(OWN_PAGE_OVER)
                else -> popPage(OWN_PAGE_UNDER)
            }
        },
        label = "ownRule",
    ) { open ->
        if (open) {
            AddRestrictionScreen(onBack = { adding = false }, viewModel = locksViewModel)
        } else {
            BackHandler(onBack = onBack)
            val s by viewModel.state.collectAsStateWithLifecycle()
            val apps by appsViewModel.state.collectAsStateWithLifecycle()
            val locks by locksViewModel.state.collectAsStateWithLifecycle()
            val rules by ruledAppsViewModel.rules.collectAsStateWithLifecycle()
            RulesContent(s, apps, rules, onBack, locks = locks, scroll = scroll, onAdd = { adding = true })
        }
    }
}

/** The Rules screen for a given state (no view models), so it can be previewed. */
@Composable
internal fun RulesContent(
    s: RulesState,
    apps: MyAppsState,
    rules: Map<String, AppRule>?,
    onBack: () -> Unit,
    locks: PhoneLocksState = PhoneLocksState(),
    scroll: ScrollState = rememberScrollState(),
    onAdd: () -> Unit = {},
) {
    val label: (String) -> String = { s.appLabels[it] ?: it }
    // The rules in force, with the child's own on top. This is null until both have loaded, and
    // the install rule waits for it too: without the child's own it could read as laxer than it is.
    val protection = locks.protection
    val guard = if (protection == null) null else s.installGuard?.let { ChildLocks.applyToGuard(it, locks.locks) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        // The header stays put: only the cards under it scroll.
        GuardianHeader(title = str(R.string.kx_rules), onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppsRules(apps, rules, locks.locks)
            ThisPhoneCard(protection, guard, label)
            RestTimesCard(s.focus, s.timeZone, locks.locks, label)
            PlacesAndAlertsCard(s)
            AddedOnPhoneCard(locks, onAdd)
            KidNote(OkIcons.Lock, KidHues.Blue, str(R.string.kx_these_are_the_rules))
            if (s.phones > 1) {
                KidNote(
                    OkIcons.Phones,
                    KidHues.Blue,
                    if (s.phones == 2) str(R.string.kx_shared_with_your_other_phone)
                    else str(R.string.kx_shared_with_your_other_x_phones, s.phones - 1),
                )
            }
        }
    }
}
