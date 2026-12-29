package com.shahaabapps.watchdog.feature.home

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** The four things Home can do for the family at once, each in a sheet of its own. */
internal enum class HomeSheet { NONE, GIVE, CLOSE, RING, SCREEN }

/**
 * The open one of Home's sheets: Give time, Close apps, Ring, See screen. Home shows it over
 * itself and "Find anything" over its own page, so both do the same thing through the same
 * [viewModel]. [first] is the child the sheet opens on; without one it is the first child.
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
) {
    if (kids.isEmpty()) return
    val context = LocalContext.current
    when (sheet) {
        HomeSheet.GIVE -> GiveTimeSheet(
            kids = kids,
            first = first,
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
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            },
            onOpenAtBedtime = { keys, only ->
                onDismiss()
                viewModel.openAtBedtime(keys, only) { ok ->
                    Toast.makeText(context, bedtimeHourText(ok, keys, kids), Toast.LENGTH_SHORT).show()
                }
            },
        )
        HomeSheet.CLOSE -> CloseAppsSheet(
            kids = kids,
            first = first,
            live = live,
            onDismiss = onDismiss,
            onClose = { keys, until ->
                onDismiss()
                viewModel.closeApps(keys, until) { ok ->
                    val text = when {
                        !ok -> str(R.string.p_that_didnt_go_through_try_again)
                        until > 0 -> str(R.string.p_apps_are_closed)
                        else -> str(R.string.p_apps_are_open_again)
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }
            },
            onOpenAtBedtime = { keys ->
                onDismiss()
                viewModel.openAtBedtime(keys, emptySet()) { ok ->
                    Toast.makeText(context, bedtimeHourText(ok, keys, kids), Toast.LENGTH_SHORT).show()
                }
            },
        )
        HomeSheet.RING -> RingSheet(
            kids = kids,
            first = first,
            onDismiss = onDismiss,
            onRing = { keys, message, only ->
                viewModel.ring(keys, message, only)
                onDismiss()
            },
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
