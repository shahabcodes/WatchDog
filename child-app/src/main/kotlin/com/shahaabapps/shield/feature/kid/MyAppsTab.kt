package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkPlainSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.sentAgo

/** One app's tile on "My apps": the app, the short line under it, whether it is closed right now, and its eye. */
internal class MyAppTile(val app: MyApp, val line: String, val closed: Boolean, val eye: Boolean = false)

/**
 * Every app the child has: those a parent has a rule for and those used today. Closed ones
 * (closed by a parent, outside their hours, new and waiting, or out of time today) are apart
 * from the ones that are open now, and each says the same thing as its tile on Home.
 */
internal fun myAppTiles(state: MyAppsState, today: List<KidApp>, nowMillis: Long): List<MyAppTile> {
    val usage = today.associateBy { it.packageName }
    val shut = state.blocked.map { it.packageName }.toSet()
    val watched = state.supervised.map { it.packageName }.toSet()
    val ruled = (state.blocked + state.restricted + state.supervised).distinctBy { it.packageName }.map { app ->
        val used = usage[app.packageName]
        val closedToday = used != null && homeAppClosed(used, nowMillis)
        val letThrough = used != null && used.allowedUntilMillis > nowMillis
        val closed = closedToday || (app.packageName in shut && !letThrough)
        val line = when {
            closed && app.asked -> str(R.string.kz_asked)
            closed && !closedToday -> str(R.string.k_closed)
            used != null -> homeAppLine(used, nowMillis)
            else -> str(R.string.k_open)
        }
        MyAppTile(app, line, closed, eye = app.packageName in watched)
    }
    val listed = ruled.map { it.app.packageName }.toSet()
    // Apps with no rule that were used today: open, as Home shows them.
    val others = today.filter { it.packageName.isNotBlank() && it.packageName !in listed }.map {
        MyAppTile(MyApp(it.packageName, it.label, it.iconBase64, detail = ""), homeAppLine(it, nowMillis), homeAppClosed(it, nowMillis))
    }
    return (ruled + others).sortedBy { it.app.label.lowercase() }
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
    val now = remember(today) { System.currentTimeMillis() }
    val tiles = myAppTiles(state, today, now)
    // Kept by package, so the sheet follows the app as its ask is sent or answered.
    var openPackage by remember { mutableStateOf<String?>(null) }
    // An app whose time is used up opens the ask for more time, as its tile on Home does.
    var moreTimeFor by remember { mutableStateOf<KidApp?>(null) }
    val askVm: AskViewModel = hiltViewModel()
    val open: (MyAppTile) -> Unit = { tile ->
        val used = today.firstOrNull { it.packageName == tile.app.packageName }
        if (used != null && homeAppTimeUp(used, now)) moreTimeFor = used else openPackage = tile.app.packageName
    }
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
            AppGroup(str(R.string.kz_open_now), tiles.filter { !it.closed }, open)
            AppGroup(str(R.string.k_closed), tiles.filter { it.closed }, open)
            if (tiles.any { it.eye }) KidNote(OkIcons.Eye, KidHues.Green, str(R.string.kz_eye_note))
        }
        KidLeafPair {
            KidLeaf(OkIcons.Rules, KidHues.Blue, str(R.string.k_all_my_rules), str(R.string.kz_everything_they_set), onRules, it)
            KidLeaf(OkIcons.Plus, KidHues.Blue, str(R.string.kz_my_own_rule), str(R.string.kz_only_stricter), onOwnRule, it)
        }
    }
    tiles.firstOrNull { it.app.packageName == openPackage }?.let { tile ->
        AppSheet(tile, state, viewModel, onDismiss = { openPackage = null })
    }
    moreTimeFor?.let { app ->
        AskTimeSheet(
            apps = today,
            first = app,
            onSend = { minutes, picked ->
                askVm.askMoreTime(minutes, picked?.packageName.orEmpty(), picked?.label.orEmpty())
                moreTimeFor = null
            },
            onDismiss = { moreTimeFor = null },
        )
    }
}

/**
 * The sheet of one app, for a page other than My apps (Home's closed tiles). [onUnknown] is
 * called when the app turns out not to be listed once the lists have loaded.
 */
@Composable
internal fun KidAppSheet(
    packageName: String,
    today: List<KidApp>,
    onDismiss: () -> Unit,
    onUnknown: () -> Unit,
    viewModel: MyAppsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) return
    val now = remember(today) { System.currentTimeMillis() }
    val tile = myAppTiles(state, today, now).firstOrNull { it.app.packageName == packageName }
    if (tile == null) {
        LaunchedEffect(packageName) { onUnknown() }
    } else {
        AppSheet(tile, state, viewModel, onDismiss)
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
                eye = tile.eye,
                onClick = { onOpen(tile) },
            )
        }
    }
}

/** The bold line beside the app's tile, and the grey one under it. */
private class SheetWords(val title: String, val line: String)

/** What the sheet says first: that an ask is waiting, that the app is closed, or the app and its rule. */
private fun sheetWords(tile: MyAppTile, blocked: Boolean, waiting: Boolean, askedAtMillis: Long): SheetWords = when {
    waiting -> SheetWords(str(R.string.ks_you_already_asked), str(R.string.ks_x_youll_hear, sentAgo(askedAtMillis)))
    blocked && tile.closed -> SheetWords(str(R.string.kw_x_is_closed, tile.app.label), str(R.string.kv_block_closed))
    else -> SheetWords(tile.app.label, listOf(tile.line, tile.app.detail).filter { it.isNotBlank() }.joinToString("\n"))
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
    val words = sheetWords(tile, blocked, waiting, asked?.askedAtMillis ?: 0L)
    // No title of its own: the app's tile, with what is true of it beside it.
    OkPlainSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(bottom = 4.dp).semantics(mergeDescendants = true) { heading() },
            ) {
                KidAppIcon(app.iconBase64, app.label, size = 60.dp)
                Column {
                    Text(words.title, color = kidColors.ink, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
                    if (words.line.isNotBlank()) Text(words.line, color = kidColors.muted, fontSize = 15.sp, lineHeight = 20.sp)
                }
            }
            when {
                waiting -> OkSoftButton(str(R.string.ks_cancel_the_ask), onClick = { viewModel.cancelAsk(asked?.askId.orEmpty()) })
                blocked -> {
                    OkButton(str(R.string.kv_ask_to_open_it), onClick = { viewModel.askAllow(app) }, icon = OkIcons.Send)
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
