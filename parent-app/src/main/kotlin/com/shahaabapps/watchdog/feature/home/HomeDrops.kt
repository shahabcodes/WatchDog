package com.shahaabapps.watchdog.feature.home

import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import java.time.ZonedDateTime

// A quick action let go on a child is done for that child at once, with no sheet in between:
// fifteen minutes for the app they asked for (else the one with the least left), their apps
// closed for an hour, their phone rung, their screen looked at. Where that cannot be done in
// one step, the sheet a tap opens is opened on that child instead.

/**
 * Does [action] for the child [key], whom it was dropped on. Returns the sheet to open on that
 * child when there is more to choose or to see ([HomeSheet.RING] opens already ringing), and
 * [HomeSheet.NONE] when it is done.
 */
internal fun dropAction(
    action: QuickAction,
    key: String,
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    viewModel: HomeViewModel,
    see: SeeScreenAsk,
): HomeSheet {
    val kid = kids.firstOrNull { it.key == key } ?: return HomeSheet.NONE
    return when (action.sheet) {
        HomeSheet.GIVE -> giveOnDrop(kid, kids, live, viewModel)
        HomeSheet.CLOSE -> closeOnDrop(action, kid, kids, live, viewModel)
        // The sheet rings as it opens, and stays to say so and to stop it.
        HomeSheet.RING -> HomeSheet.RING
        HomeSheet.SCREEN -> {
            // Home stays; the picture opens over it when the device has sent it.
            see.ask(kid.phoneId)
            HomeSheet.NONE
        }
        HomeSheet.NONE -> HomeSheet.NONE
    }
}

/** Fifteen minutes for the app [kid] is asking about, else for the one with the least left. With no limit to add to, the sheet says so. */
private fun giveOnDrop(kid: HomeKid, kids: List<HomeKid>, live: Map<String, HomeLive>, viewModel: HomeViewModel): HomeSheet {
    val apps = giveChoices(listOf(kid), live, ALL_DEVICES)
    val asked = giveStart(kids, live)?.takeIf { it.key == kid.key }?.appPackage
    val app = apps?.firstOrNull { it.packageName == asked } ?: apps?.firstOrNull() ?: return HomeSheet.GIVE
    giveAndTell(viewModel, kids, setOf(kid.key), emptySet(), listOf(app), DROP_MINUTES)
    return HomeSheet.NONE
}

/**
 * One hour closed for [kid]. A child whose apps are closed already, or who is in bedtime, has the
 * sheet instead, which offers to open them; the action that opens ([QuickAction.opens]) opens them here.
 */
private fun closeOnDrop(
    action: QuickAction,
    kid: HomeKid,
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    viewModel: HomeViewModel,
): HomeSheet {
    val keys = setOf(kid.key)
    val shut = closedDevice(live[kid.key]) != null
    val failed = { str(R.string.p_that_didnt_go_through_try_again) }
    return when {
        shut && action.opens -> {
            viewModel.closeApps(keys, 0L) { ok -> if (ok) str(R.string.p_apps_are_open_again) else failed() }
            HomeSheet.NONE
        }
        shut || asleepPhones(live[kid.key]).isNotEmpty() -> HomeSheet.CLOSE
        else -> {
            val until = closeUntil(CloseFor.HOUR, ZonedDateTime.now())
            viewModel.closeApps(keys, until) { ok -> if (ok) closedText(keys, kids, CloseFor.HOUR) else failed() }
            HomeSheet.NONE
        }
    }
}

/** Gives [minutes] of [apps] to the children in [keys] (on the devices in [only], or all), and says so, or that it did not go through. */
internal fun giveAndTell(
    viewModel: HomeViewModel,
    kids: List<HomeKid>,
    keys: Set<String>,
    only: Set<String>,
    apps: List<TimedApp>,
    minutes: Int,
) {
    val name = whoLabel(keys, kids).replaceFirstChar { it.uppercase() }
    val what = apps.singleOrNull()?.label ?: str(R.string.pb_every_app)
    val given = if (keys.size > 1) R.string.pb_x_have_x_more_minutes_of_x else R.string.pb_x_has_x_more_minutes_of_x
    viewModel.giveTime(keys, only, apps, minutes) { gifts ->
        if (gifts == null) {
            OkToasts.show(str(R.string.p_that_didnt_go_through_try_again))
        } else {
            // With Undo: it takes the same minutes back off.
            OkToasts.show(str(given, name, minutes, what), str(R.string.p_undo)) {
                viewModel.takeBack(gifts, minutes) { ok ->
                    OkToasts.show(str(if (ok) R.string.pw_put_back else R.string.p_that_didnt_go_through_try_again))
                }
            }
        }
    }
}
