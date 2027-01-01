package com.shahaabapps.watchdog.feature.find

import androidx.compose.ui.graphics.vector.ImageVector
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceIcon
import com.shahaabapps.watchdog.feature.kids.deviceKindName
import com.shahaabapps.watchdog.feature.overview.RULES_PAGE_ALERTS
import com.shahaabapps.watchdog.feature.overview.RULES_PAGE_BEDTIME
import com.shahaabapps.watchdog.feature.overview.RULES_PAGE_SCHOOL
import com.shahaabapps.watchdog.feature.overview.RULES_SHEET_NEW_APPS
import com.shahaabapps.watchdog.feature.overview.RULES_SHEET_POPUPS
import com.shahaabapps.watchdog.feature.overview.RULES_SHEET_ZONE
import com.shahaabapps.watchdog.feature.overview.phoneOf

/** Where a found thing opens. A tab is one of a child's main pages; a page stacks on top. */
internal sealed interface FindTarget {
    data class ChildTab(val tab: String) : FindTarget
    data class ChildPage(val page: String) : FindTarget

    /**
     * One of the pages inside a child's Rules ("Tell me when", Bedtime, School): Rules opens showing it, and Back
     * leaves it for Rules. Or one of Rules' sheets (new apps, pop-ups, the time zone): Rules opens with it over it.
     */
    data class RulesPage(val page: String) : FindTarget
    data class Page(val route: String) : FindTarget
    data object Tour : FindTarget

    /** Something done at once: Home's sheet for it opens over the search page, on the child chosen there. */
    data class Do(val action: FindAction) : FindTarget

    /** The Map on the child's day, ready to be replayed. */
    data object Replay : FindTarget

    /** Quick setup itself, for the child chosen on the search page. */
    data object QuickSetup : FindTarget
}

/** What "Do it now" can do without leaving the search page: the four things Home's quick actions do. */
internal enum class FindAction { GIVE, CLOSE, RING, SCREEN }

/** One thing "Find anything" can lead to. [words] are extra words people may type, never shown. */
internal class FindItem(
    val icon: ImageVector,
    val title: String,
    val detail: String,
    val target: FindTarget,
    val words: String,
    /** Listed before anything is typed. */
    val often: Boolean = false,
    /** The saved places: the Map it opens shows their list, not where the child is. */
    val places: Boolean = false,
)

/**
 * What can be done at once for the child called [name], as rows a typed word finds ("ring", "give
 * time"). While that child's apps are [closed], closing them reads as opening them again. When
 * their one device said what [kind] it is, ringing says so, and a computer has no place to follow.
 */
internal fun findActions(name: String, closed: Boolean = false, kind: DeviceKind? = null): List<FindItem> = listOfNotNull(
    FindItem(
        OkIcons.Clock, str(R.string.find_give_15_more_minutes), str(R.string.find_to_x_now, name),
        FindTarget.Do(FindAction.GIVE), "time extra bonus more minutes give play longer",
    ),
    FindItem(
        if (closed) OkIcons.Sun else OkIcons.Moon,
        str(if (closed) R.string.py_open_the_apps_again else R.string.find_close_all_apps_now),
        str(if (kind == DeviceKind.COMPUTER) R.string.pw_on_x_s_computer else R.string.find_on_x_s_phone, name),
        FindTarget.Do(FindAction.CLOSE), "stop pause block lock turn off screen time end dinner now close open apps",
    ),
    FindItem(
        OkIcons.Bell, str(ringWords(kind)), str(R.string.find_with_a_message),
        FindTarget.Do(FindAction.RING), "call lost find loud sound alarm ring",
    ),
    FindItem(
        OkIcons.Camera, str(R.string.py_see_the_screen_now), str(R.string.py_x_s_screen, name),
        FindTarget.Do(FindAction.SCREEN), "screenshot picture look watch screen capture see",
    ),
    FindItem(
        OkIcons.Route, str(R.string.py_replay_the_day), str(R.string.find_every_stop),
        FindTarget.Replay, "history route trip walked yesterday places replay day",
    ).takeIf { kind != DeviceKind.COMPUTER },
)

private fun ringWords(kind: DeviceKind?): Int = when (kind) {
    DeviceKind.TABLET -> R.string.pr5_ring_the_tablet
    DeviceKind.COMPUTER -> R.string.pw_ring_the_computer
    else -> R.string.find_ring_the_phone
}

/** Everything that can be found, for the child called [name]: what is done at once first, then the pages. */
@Suppress("LongMethod") // One line per place: a list, not logic.
internal fun findItems(name: String, closed: Boolean = false, kind: DeviceKind? = null): List<FindItem> {
    val phone = phoneOf(name, kind)
    val settings = str(R.string.p_settings)
    val family = str(R.string.p_family)
    return findActions(name, closed, kind) + listOf(
        FindItem(
            OkIcons.Clock, str(R.string.find_time_limit), phone,
            FindTarget.ChildTab("screentime"), "limit minutes hour screen time daily", true,
        ),
        FindItem(OkIcons.Lock, str(R.string.find_close_an_app), phone, FindTarget.ChildTab("screentime"), "block stop lock ban close"),
        FindItem(
            OkIcons.Moon, str(R.string.find_bedtime), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_PAGE_BEDTIME), "sleep night rest bed", true,
        ),
        FindItem(
            OkIcons.School, str(R.string.find_school_time), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_PAGE_SCHOOL), "school class lesson focus study",
        ),
        FindItem(
            OkIcons.Plus, str(R.string.find_new_apps), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_SHEET_NEW_APPS), "install play store new wait decide review", true,
        ),
        FindItem(
            OkIcons.Box, str(R.string.px_downloaded_files), str(R.string.p_rules),
            FindTarget.ChildPage("installguard"), "install download file apk sideload outside play store",
        ),
        FindItem(
            OkIcons.Popup, str(R.string.px_pop_ups_and_split_screen), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_SHEET_POPUPS), "popup pop up split screen small window floating picture",
        ),
        FindItem(
            OkIcons.Zone, str(R.string.p_time_zone), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_SHEET_ZONE), "timezone zone travel abroad clock country city",
        ),
        FindItem(
            OkIcons.Pin, str(R.string.p_places), str(R.string.p_map),
            FindTarget.ChildTab("map"), "place places saved home school arrive leave geofence add", places = true,
        ),
        FindItem(
            OkIcons.Shield, str(R.string.find_protection), str(R.string.p_rules),
            FindTarget.ChildPage("rules"), "uninstall remove safe protect pin",
        ),
        FindItem(
            OkIcons.Edit, str(R.string.find_own_rules, name), str(R.string.find_made_on_their_phone),
            FindTarget.ChildPage("childlocks"), "child added self own",
        ),
        FindItem(
            OkIcons.Bell, str(R.string.find_answer_a_request), str(R.string.p_inbox),
            FindTarget.ChildPage("alerts"), "ask asks permission approve deny waiting more time",
        ),
        FindItem(
            OkIcons.Route, str(R.string.find_where), str(R.string.p_map),
            FindTarget.ChildTab("map"), "where location map gps find trip place places arrive leave home school geofence",
        ),
        FindItem(
            OkIcons.Siren, str(R.string.find_tell_me_when), str(R.string.p_rules),
            FindTarget.RulesPage(RULES_PAGE_ALERTS),
            "alert alerts notify warn switched off date time clock fake location travel check tried closed", true,
        ),
        FindItem(
            deviceIcon(kind),
            if (kind == DeviceKind.COMPUTER) deviceKindName(kind) else str(R.string.find_phone_battery),
            phone,
            FindTarget.ChildPage("phone"), "offline charge usb internet battery signal temperature computer pc",
        ),
        FindItem(
            OkIcons.Camera, str(R.string.find_screenshots), phone, FindTarget.ChildPage("watched"), "screenshot picture see screen watch",
        ),
        FindItem(
            OkIcons.Wifi, str(R.string.find_check_connection), phone, FindTarget.ChildPage("verify"), "connection test check working sync",
        ),
        FindItem(
            OkIcons.User, str(R.string.find_name_and_picture), family,
            FindTarget.Page("manage"), "photo rename profile avatar name picture",
        ),
        FindItem(OkIcons.Plus, str(R.string.p_add_a_child), family, FindTarget.Page("add"), "new phone link pair connect child", true),
        FindItem(
            OkIcons.Users, str(R.string.find_parents), family,
            FindTarget.Page("manage"), "mother father guardian parent leave remove invite",
        ),
        FindItem(
            OkIcons.Sync, str(R.string.find_new_phone), family,
            FindTarget.Page("manage"), "lost broken replace restore reset bring rules back",
        ),
        FindItem(
            OkIcons.Globe, str(R.string.settings_language), settings,
            FindTarget.Page("settings"), "english arabic language عربي عربية", true,
        ),
        FindItem(
            OkIcons.Letters, str(R.string.find_bigger_text), settings,
            FindTarget.Page("settings"), "font size large read glasses text", true,
        ),
        FindItem(
            OkIcons.Calendar, str(R.string.find_weekend_days), settings, FindTarget.Page("settings"), "friday saturday sunday week weekend",
        ),
        FindItem(
            OkIcons.Sun, str(R.string.find_dark_or_light), settings,
            FindTarget.Page("settings"), "theme night mode colour color dark light",
        ),
        FindItem(
            OkIcons.Layers, str(R.string.find_map_style), settings, FindTarget.Page("settings"), "satellite 3d bright muted map style",
        ),
        FindItem(
            OkIcons.Key, str(R.string.find_two_step), settings,
            FindTarget.Page("security"), "authenticator code security 2fa mfa backup two factor",
        ),
        FindItem(
            OkIcons.Lock, str(R.string.find_change_password), settings, FindTarget.Page("password"), "security login account password",
        ),
        FindItem(
            OkIcons.Book, str(R.string.find_guide), str(R.string.find_short_chapters),
            FindTarget.Page("guide"), "help how manual learn support guide",
        ),
        FindItem(
            OkIcons.Tour, str(R.string.find_tour), str(R.string.find_on_the_real_screens),
            FindTarget.Tour, "tour show walk through learn start",
        ),
        FindItem(
            OkIcons.Log, str(R.string.find_help_report), str(R.string.find_a_log),
            FindTarget.Page("diagnostics"), "bug error problem support report log",
        ),
        FindItem(OkIcons.Leave, str(R.string.find_sign_out), settings, FindTarget.Page("settings"), "logout leave account sign out"),
        FindItem(
            OkIcons.Trash, str(R.string.find_delete_account), settings,
            FindTarget.Page("deleteAccount"), "remove erase close delete account",
        ),
        // Last, so it never stands before a page found by the same word.
        FindItem(
            OkIcons.Tour, str(R.string.p_quick_setup), str(R.string.py_ready_made_rules_in_one_minute),
            FindTarget.QuickSetup, "quick setup four answers age",
        ),
    ).filter { kind != DeviceKind.COMPUTER || !it.onlyPhone }
}

/** Something a computer has none of: a place, downloaded files to hold back, pop-ups. */
private val FindItem.onlyPhone: Boolean
    get() = target in PHONE_PLACES

private val PHONE_PLACES = setOf(
    FindTarget.ChildTab("map"), FindTarget.ChildPage("installguard"), FindTarget.RulesPage(RULES_SHEET_POPUPS),
)

/** One "Do it now" tile: a picture, a few words, and what it opens. */
internal class FindNow(val icon: ImageVector, val title: String, val target: FindTarget)

/**
 * What is done most, for the child called [name]. Time, closing, ringing and the screen open
 * Home's own sheet for that; the rest open their page, and Quick setup opens Quick setup itself.
 * While that child's apps are [closed], the second tile opens them again.
 */
internal fun findNow(name: String, closed: Boolean = false, kind: DeviceKind? = null): List<FindNow> =
    findActions(name, closed, kind).filter { it.target is FindTarget.Do }.map { FindNow(it.icon, it.title, it.target) } + listOfNotNull(
        FindNow(OkIcons.Pin, str(R.string.py_where_is_x, name), FindTarget.ChildTab("map")).takeIf { kind != DeviceKind.COMPUTER },
        FindNow(OkIcons.Route, str(R.string.py_replay_the_day), FindTarget.Replay).takeIf { kind != DeviceKind.COMPUTER },
        FindNow(OkIcons.Tour, str(R.string.p_quick_setup), FindTarget.QuickSetup),
    )

private val ARABIC_MARKS = Regex("[\u064B-\u0652\u0640]")
private val NOT_A_LETTER = Regex("[^\\p{L}\\p{N} ]")

/** Lower case, without Arabic vowel marks, with the letters people swap written one way. */
internal fun plainWords(text: String): List<String> =
    text.lowercase()
        .replace(ARABIC_MARKS, "")
        .replace(Regex("[\u0623\u0625\u0622]"), "\u0627")
        .replace('\u0629', '\u0647')
        .replace('\u0649', '\u064A')
        .replace(NOT_A_LETTER, " ")
        .split(' ')
        .filter { it.isNotEmpty() }

private const val TITLE_SCORE = 3.0
private const val WORD_SCORE = 1.5
private const val NEAR_SCORE = 0.6
private const val NEAR_MIN = 4
private const val ORDER_STEP = 0.001

/**
 * What [query] finds, best first. Every typed word must start a word of the
 * title or of the hidden words, or be one letter away from one.
 */
internal fun hunt(query: String, items: List<FindItem>): List<FindItem> {
    val typed = plainWords(query)
    if (typed.isEmpty()) return emptyList()
    return items.mapIndexedNotNull { i, item ->
        val title = plainWords(item.title)
        val rest = plainWords(item.words + " " + item.detail)
        var score = 0.0
        for (word in typed) {
            score += when {
                title.any { it.startsWith(word) || (word.length >= NEAR_MIN && it.startsWith("\u0627\u0644$word")) } -> TITLE_SCORE
                rest.any { it.startsWith(word) } -> WORD_SCORE
                word.length >= NEAR_MIN && (title + rest).any { it.length >= NEAR_MIN && near(it, word) } -> NEAR_SCORE
                else -> return@mapIndexedNotNull null
            }
        }
        (score - i * ORDER_STEP) to item
    }.sortedByDescending { it.first }.map { it.second }
}

/** True when [word] is the start of [target] with one letter wrong, missing, extra or swapped. */
internal fun near(target: String, word: String): Boolean {
    val t = target.take(word.length + 1)
    for (cut in listOf(t, t.dropLast(1))) {
        if (cut.isNotEmpty() && oneEdit(cut, word)) return true
    }
    return false
}

private fun oneEdit(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    return a.drop(i + 1) == b.drop(i + 1) || a.drop(i) == b.drop(i + 1) || a.drop(i + 1) == b.drop(i) ||
        (i + 1 < a.length && i + 1 < b.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.drop(i + 2) == b.drop(i + 2))
}
