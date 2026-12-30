package com.shahaabapps.watchdog.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.AskText

/** The four things Home can do for the family at once, each in a sheet of its own. */
internal enum class HomeSheet { NONE, GIVE, CLOSE, RING, SCREEN }

/**
 * The open one of Home's sheets: Give time, Close apps, Ring, See screen. Home shows it over
 * itself and "Find anything" over its own page, so both do the same thing through the same
 * [viewModel]. [first] is the child the sheet opens on; without one it is the first child,
 * or for Give time the child who is asking ([asking]).
 */
@Composable
internal fun HomeActionSheet(
    sheet: HomeSheet,
    kids: List<HomeKid>,
    live: Map<String, HomeLive>,
    viewModel: HomeViewModel,
    onDismiss: () -> Unit,
    openApps: (phoneId: String) -> Unit,
    openChild: (phoneId: String) -> Unit,
    first: String? = null,
    asking: GiveStart? = null,
) {
    if (kids.isEmpty()) return
    when (sheet) {
        HomeSheet.GIVE -> GiveTimeSheet(
            kids = kids,
            first = first,
            start = asking,
            live = live,
            onDismiss = onDismiss,
            onSetLimit = { phone ->
                onDismiss()
                openApps(phone)
            },
            onGive = { keys, only, apps, minutes ->
                onDismiss()
                val name = whoLabel(keys, kids).replaceFirstChar { it.uppercase() }
                val what = apps.singleOrNull()?.label ?: str(R.string.pb_every_app)
                val given = if (keys.size > 1) R.string.pb_x_have_x_more_minutes_of_x else R.string.pb_x_has_x_more_minutes_of_x
                viewModel.giveTime(keys, only, apps, minutes) { ok ->
                    val text = if (ok) str(given, name, minutes, what) else str(R.string.p_that_didnt_go_through_try_again)
                    OkToasts.show(text)
                }
            },
            onOpenAtBedtime = { keys, only ->
                onDismiss()
                viewModel.openAtBedtime(keys, only) { ok ->
                    OkToasts.show(bedtimeHourText(ok, keys, kids))
                }
            },
        )
        HomeSheet.CLOSE -> CloseAppsSheet(
            kids = kids,
            first = first,
            live = live,
            onDismiss = onDismiss,
            onClose = { keys, until, howLong ->
                onDismiss()
                // Said with Undo, which puts back what each device had before.
                viewModel.closeApps(keys, until) { ok ->
                    when {
                        !ok -> str(R.string.p_that_didnt_go_through_try_again)
                        // Who, and for how long: "Leo's apps are closed for 1 hour".
                        howLong != null -> closedText(keys, kids, howLong)
                        else -> str(R.string.p_apps_are_open_again)
                    }
                }
            },
            onOpenAtBedtime = { keys ->
                onDismiss()
                viewModel.openAtBedtime(keys, emptySet()) { ok ->
                    OkToasts.show(bedtimeHourText(ok, keys, kids))
                }
            },
        )
        HomeSheet.RING -> RingSheet(
            kids = kids,
            first = first,
            onDismiss = onDismiss,
            // The sheet stays open and says that it rings; "Done" closes it.
            onRing = { keys, message, only -> viewModel.ring(keys, message, only) },
            follow = remember(viewModel) { RingFollow(viewModel::ringAnswered, viewModel::stopRing) },
        )
        HomeSheet.SCREEN -> SeeScreenSheet(
            kids = kids,
            first = first,
            onDismiss = onDismiss,
            onSee = { key, phone ->
                viewModel.seeScreen(key, phone)
                onDismiss()
                // The picture arrives on that device's own page.
                openChild(phone)
            },
        )
        HomeSheet.NONE -> Unit
    }
}

/** What is said after "one more hour" at bedtime: "Leo's apps are open for one more hour", or that it did not go. */
internal fun bedtimeHourText(ok: Boolean, keys: Set<String>, kids: List<HomeKid>): String {
    val name = kids.singleOrNull { it.key in keys }?.name
    return when {
        !ok -> str(R.string.p_that_didnt_go_through_try_again)
        name != null -> str(R.string.ph2_x_s_apps_are_open_for_one_more_hour, name)
        else -> str(R.string.ph2_apps_are_open_for_one_more_hour)
    }
}

/**
 * What is said once the apps of the children in [keys] are closed: who and how long.
 * "Leo's apps are closed for 1 hour", "Apps are closed for both until morning".
 */
internal fun closedText(keys: Set<String>, kids: List<HomeKid>, howLong: CloseFor): String {
    val one = kids.singleOrNull { it.key in keys }.takeIf { keys.size == 1 }
    val morning = howLong == CloseFor.MORNING
    val time = AskText.duration(howLong.minutes)
    return when {
        one != null && morning -> str(R.string.pz_x_s_apps_are_closed_until_morning, one.name)
        one != null -> str(R.string.pz_x_s_apps_are_closed_for_x, one.name, time)
        morning -> str(R.string.pz_apps_are_closed_for_x_until_morning, whoLabel(keys, kids))
        else -> str(R.string.pz_apps_are_closed_for_x_for_x, whoLabel(keys, kids), time)
    }
}

/** What Give time opens on while a child is asking: that child, with the minutes and the app they asked for. */
internal data class GiveStart(val key: String, val minutes: Int, val appPackage: String)

/**
 * Where Give time starts for the newest waiting ask: its child, the minutes asked when
 * they are one of the lengths offered (else the shortest), and the app asked for.
 */
internal fun giveStart(kids: List<HomeKid>, live: Map<String, HomeLive>): GiveStart? =
    waitingAsks(kids, live).firstOrNull()?.let { (kid, ask) ->
        GiveStart(kid.key, ask.minutes.takeIf { it in GIVE_MINUTES } ?: GIVE_MINUTES.first(), ask.appPackage)
    }
