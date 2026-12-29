package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.askedAgo

/** One app's tile on "My apps": the app, the short line under it, and whether it is closed right now. */
internal class MyAppTile(val app: MyApp, val line: String, val closed: Boolean)

/**
 * The apps a parent has a rule for, as tiles: closed ones (closed by the parent, new and
 * waiting, or out of time today) apart from the ones that are open now.
 */
internal fun myAppTiles(state: MyAppsState, today: List<KidApp>, nowMillis: Long): List<MyAppTile> {
    val usage = today.associateBy { it.packageName }
    val closed = state.blocked.map { MyAppTile(it, if (it.asked) str(R.string.kz_asked) else str(R.string.k_closed), closed = true) }
    val shut = closed.map { it.app.packageName }.toSet()
    val open = (state.restricted + state.supervised)
        .distinctBy { it.packageName }
        .filter { it.packageName !in shut }
        .map { app ->
            val used = usage[app.packageName]
            val limit = used?.limitMinutes
            val timeUp = used != null && limit != null && used.minutes >= limit && used.allowedUntilMillis <= nowMillis
            MyAppTile(app, used?.let { homeAppLine(it, nowMillis) } ?: str(R.string.k_open), closed = timeUp)
        }
    return (closed + open).sortedBy { it.app.label.lowercase() }
}

/** "My apps": which apps are open now and which are closed. Tapping one says why, and offers the asks. */
@Composable
internal fun KidMyApps(
    today: List<KidApp>,
    onRules: () -> Unit,
    onOwnRule: () -> Unit,
    viewModel: MyAppsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now = remember { System.currentTimeMillis() }
    val tiles = myAppTiles(state, today, now)
    // Kept by package, so the sheet follows the app as its ask is sent or answered.
    var openPackage by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .kidWash()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KidPageTitle(str(R.string.k_my_apps))
        if (state.loading) {
            // Not loaded yet: say so, never an empty list.
            KidLoadingCard(str(R.string.k_loading_your_apps))
        } else {
            AppGroup(str(R.string.kz_open_now), tiles.filter { !it.closed }) { openPackage = it.app.packageName }
            AppGroup(str(R.string.k_closed), tiles.filter { it.closed }) { openPackage = it.app.packageName }
            if (state.supervised.isNotEmpty()) KidNote(OkIcons.Eye, KidHues.Green, str(R.string.kz_eye_note))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            val half = Modifier.weight(1f)
            KidLeaf(OkIcons.Rules, KidHues.Blue, str(R.string.k_all_my_rules), str(R.string.kz_everything_they_set), onRules, half)
            KidLeaf(OkIcons.Plus, KidHues.Blue, str(R.string.kz_my_own_rule), str(R.string.kz_only_stricter), onOwnRule, half)
        }
    }
    tiles.firstOrNull { it.app.packageName == openPackage }?.let { tile ->
        AppSheet(tile, state, viewModel, onDismiss = { openPackage = null })
    }
}

/** A card of app tiles under its name; nothing at all when there are none. */
@Composable
private fun AppGroup(title: String, tiles: List<MyAppTile>, onOpen: (MyAppTile) -> Unit) {
    if (tiles.isEmpty()) return
    KidCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp), spacing = 12.dp) {
        KidLabel(title)
        KidTileGrid(tiles) { tile, modifier ->
            KidAppTile(
                label = tile.app.label,
                iconBase64 = tile.app.iconBase64,
                line = tile.line,
                modifier = modifier,
                dim = tile.closed,
                onClick = { onOpen(tile) },
            )
        }
    }
}

/** What the rule on one app is, and the asks a child can send about it. */
@Composable
private fun AppSheet(tile: MyAppTile, state: MyAppsState, viewModel: MyAppsViewModel, onDismiss: () -> Unit) {
    val app = tile.app
    val blocked = state.blocked.any { it.packageName == app.packageName }
    // The same row as it is listed under "has limits", for its set hours and the ask about them.
    val hours = state.restricted.firstOrNull { it.packageName == app.packageName && it.hasHours }
    val waiting = if (blocked) app.asked else hours?.askedHours == true
    val asked = if (blocked) app else hours
    OkSheet(app.label, onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AppIcon(base64 = app.iconBase64, label = app.label, size = 60.dp)
                Column {
                    Text(
                        if (waiting) str(R.string.kx_asked_your_parent) else tile.line,
                        color = kidColors.ink,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (waiting) askedAgo(asked?.askedAtMillis ?: 0L) else app.detail,
                        color = kidColors.muted,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
            when {
                waiting -> OkSoftButton(str(R.string.k_cancel), onClick = { viewModel.cancelAsk(asked?.askId.orEmpty()) })
                blocked -> {
                    OkButton(str(R.string.k_ask_to_allow_it), onClick = { viewModel.askAllow(app) }, icon = OkIcons.Send)
                    OkSoftButton(str(R.string.k_ask_to_use_it_with_screenshots), onClick = { viewModel.askSupervised(app) })
                    SheetNote(str(R.string.k_ask_to_use_it_with_screenshots_2))
                }
                hours != null -> {
                    OkButton(str(R.string.k_ask_for_any_time), onClick = { viewModel.askLiftHours(hours) }, icon = OkIcons.Send)
                    SheetNote(str(R.string.k_ask_for_any_time_asks_your_parent))
                }
            }
            if (!waiting && asked?.notNow == true) SheetNote(str(R.string.k_your_parent_said_not_now_you_can))
        }
    }
}

@Composable
private fun SheetNote(text: String) {
    Text(text, color = kidColors.muted, fontSize = 14.5.sp, lineHeight = 20.sp)
}
