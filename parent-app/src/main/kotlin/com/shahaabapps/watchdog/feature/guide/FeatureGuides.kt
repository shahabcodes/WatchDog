package com.shahaabapps.watchdog.feature.guide

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.tour.LocalTour
import com.shahaabapps.core.ui.tour.TourStep

/**
 * One short live guide per feature: coach marks over the real controls, started
 * from a "Show me how" button on that feature's screen or from its chapter in the
 * App guide. Built from [Walkthrough]'s steps (the same wording) plus steps for
 * screens the walk-through doesn't cover. A step whose control isn't showing is
 * skipped by the tour, as in the walk-through.
 */
object FeatureGuides {
    const val DASHBOARD = "dashboard"
    const val FOCUS = "focus"
    const val PROTECTION = "protection"
    const val SCREENSHOTS = "screenshots"
    const val PHONE = "phone"
    const val MAP = "map"
    const val TODAY = "today"
    const val APPS = "apps"
    const val BELL = "bell"
    const val CHILDREN = "children"
    const val SETTINGS = "settings"
    const val DIAGNOSTICS = "diagnostics"
    /** App installs keeps its own guide ([com.shahaabapps.watchdog.feature.installguard.InstallGuide]). */
    const val INSTALLS = "installs"

    // Screen keys understood by ParentShell's TourNavigator.
    private const val HOME = "overview"
    private const val RULES = "rules"
    private const val PHONE_SCREEN = "phone"
    private const val ALERTS = "alerts"

    private fun step(screen: String, target: String, title: String, text: String, scene: String? = null, id: String = target) =
        GuideWords.of(TourStep(id = id, screen = screen, target = target, title = title, text = text, scene = scene))

    /** Steps the walk-through doesn't have (new screens and controls). */
    private val extra: Map<String, TourStep> = listOf(
        step(HOME, "home.settings", "Settings", "Look, map style, language, your account and signing out."),
        // Protection sheet
        step(RULES, "prot.uninstall", "Needs a PIN to remove", "Switch it on and set a PIN of 15 to 20 " +
            "digits: Okiddo Kids then can't be removed without it. Keep the PIN somewhere safe.", scene = "home.protection"),
        step(RULES, "prot.lock", "Lock the phone settings", "Keeps your child out of the Settings pages that switch Okiddo Kids off. " +
            "Pages for " +
            "permissions you request from Okiddo still open, until they're granted.", scene = "home.protection"),
        step(RULES, "prot.newApps", "When a new app is installed", "Choose what happens to apps your child installs: \"Wait " +
            "for you\" keeps them closed until you review them, \"Open with screenshots\" lets them work " +
            "while you get screenshots, and \"Open right away\" allows them. \"Downloaded files\" checks " +
            "installs and updates from outside the Play Store.", scene = "home.protection"),
        step(RULES, "prot.popups", "Pop-ups and split screen", "\"Always closed\", \"Closed at rest " +
            "times\" or \"Allowed\". Windows that aren't allowed are covered and closed.", scene = "home.protection"),
        step(RULES, "prot.alerts", "Tell me when", "Pick which warnings reach you: something switched off, the " +
            "clock changed, a fake location, travelling, the phone going quiet, closed app attempts.", scene = "home.protection"),
        step(RULES, "prot.save", "Save", "Nothing changes until you tap Save. Closing the sheet with changes asks before discarding " +
            "them.", scene = "home.protection"),
        // Phone screen
        step(PHONE_SCREEN, "phone.battery", "Battery and temperature", "The level, whether it's charging or how fast it " +
            "drains, and how warm the phone is. Tap a tile for an hour-by-hour list."),
        step(PHONE_SCREEN, "phone.location", "Location", "A green tick means location is updating normally. An orange icon " +
            "explains the problem and how to fix it on their phone; problems also show on the child's page."),
        step(PHONE_SCREEN, "phone.tracking", "Location tracking", "\"Exact\", \"Balanced\" or \"Saver\". " +
            "\"Balanced\" is recommended: precise while moving, light on battery when still."),
        step(PHONE_SCREEN, "phone.permissions", "What Okiddo Kids may do", "What Okiddo Kids is allowed to do on " +
            "their phone, with a green or red dot. Tap \"Request\" on one that is off: your child gets a " +
            "notification that opens the right setting."),
        // Bell: the ask card's controls (one card, three steps)
        step(
            ALERTS, "alerts.request", id = "alerts.approve", title = "Approve",
            text = "One tap gives what your child asked for, or 30 minutes. Tap the ask itself to open it on its own page: " +
                "the minutes go up and down in fives, then \"Give …\" or \"Not now\", and \"Until a time, always, or with " +
                "screenshots\" for the other ways to say yes.",
        ),
        step(
            ALERTS, "alerts.request", id = "alerts.notNow", title = "Not now",
            text = "Turns the ask down; \"Undo\" stays up for about ten seconds to take it back, and your child hears nothing " +
                "until then. Your child is told kindly and can ask again later.",
        ),
        // Manage children
        step("manage", "menu.rename", "Rename", "Changes the child's name in both apps.", scene = "manage.menu"),
        step("manage", "manage.merge", "Join a device already linked", "One child with two devices? Join them so they show as one child " +
            "and share rules. Each device still counts its own time.", scene = "manage.menu"),
    ).associateBy { it.id }

    private val walk: Map<String, TourStep> by lazy { Walkthrough.steps.associateBy { it.id } }

    private fun pick(vararg ids: String): List<String> = ids.toList()

    /** Whether a step id exists (tests check every guide's ids do). */
    internal fun resolves(stepId: String): Boolean = extra.containsKey(stepId) || walk.containsKey(stepId)

    /**
     * The steps of the guide named [id] (one of the constants above), or empty. With
     * [from], it starts at the first step on that screen (all of them if none is).
     */
    fun steps(id: String, from: String? = null): List<TourStep> {
        val all = ids(id).mapNotNull { extra[it] ?: walk[it] }
        if (from == null) return all
        return all.dropWhile { it.screen != from }.ifEmpty { all }
    }

    /** The step ids of the guide named [id], in order. */

    internal fun ids(id: String): List<String> = when (id) {
        DASHBOARD -> pick(
            "home.switcher", "home.bell", "home.status", "home.screentime",
            "home.ring", "home.locate", "home.focus",
            "home.protectionIncomplete", "home.pendingApps",
            "home.week", "home.phone", "home.bedtime", "home.focusCard", "home.protection",
        )
        FOCUS -> pick("home.focus", "focus.bedtime", "focus.school", "focus.zone", "focus.save")
        PROTECTION -> pick("home.protection", "prot.uninstall", "prot.lock", "prot.newApps", "prot.popups", "prot.alerts", "prot.save")
        SCREENSHOTS -> pick("shot.capture", "shot.gallery")
        PHONE -> pick("phone.battery", "phone.location", "phone.tracking", "phone.permissions")
        MAP -> pick(
            "map.mode", "map.fresh", "map.recenter", "map.add", "add.categories", "add.area",
            "map.places", "places.list", "places.recent",
        )
        TODAY -> pick("map.mode", "today.pickers", "today.sheet", "today.play", "today.speed", "today.fit")
        APPS -> pick(
            "activity.total", "activity.search", "activity.sort", "activity.app", "activity.waiting",
            "rule.block", "rule.limit", "rule.hours", "rule.save",
        )
        BELL -> pick("alerts.title", "alerts.request", "alerts.approve", "alerts.notNow", "alerts.history", "alerts.clear")
        CHILDREN -> pick(
            "sheet.child", "sheet.add", "sheet.manage",
            "manage.card", "menu.rename", "menu.parents", "menu.restoreScan",
            "menu.restoreGallery", "menu.remove", "manage.merge", "manage.restoreWaiting", "manage.add",
        )
        SETTINGS -> pick(
            "settings.appearance", "settings.mapStyle", "settings.twoFactor", "settings.password",
            "settings.reset", "settings.signout", "settings.guide", "settings.readGuide",
            "settings.diagnostics", "settings.about",
        )
        DIAGNOSTICS -> pick("diag.collect", "diag.sources", "diag.refresh", "diag.copy", "diag.share")
        else -> emptyList()
    }

    /** Every guide with steps of its own (App installs runs its own). */
    val all: List<String> = listOf(
        DASHBOARD, FOCUS, PROTECTION, SCREENSHOTS, PHONE, MAP, TODAY, APPS, BELL, CHILDREN, SETTINGS, DIAGNOSTICS,
    )

    /** App guide chapter id to its live guide; chapters not listed are text-only topics. */
    private val chapterGuides: Map<String, String> = mapOf(
        "home" to DASHBOARD,
        "quick_actions" to DASHBOARD,
        "phone_health" to PHONE,
        "screen_capture" to SCREENSHOTS,
        "map_places" to MAP,
        "today_history" to TODAY,
        "activity" to APPS,
        "app_rules" to APPS,
        "requests" to BELL,
        "alerts" to BELL,
        "focus_modes" to FOCUS,
        "protection" to PROTECTION,
        "app_installs" to INSTALLS,
        "manage_children" to CHILDREN,
        "settings" to SETTINGS,
        "security" to SETTINGS,
        "diagnostics" to DIAGNOSTICS,
    )

    /** The live guide for an App guide chapter, or null when it has none (text-only topics). */
    fun forChapter(chapterId: String): String? = chapterGuides[chapterId]
}

/**
 * A "?" that runs [guide] (a [FeatureGuides] id) over this screen. With [from] (a
 * tour screen key) it starts at that screen's first step, so a guide that also
 * covers other screens doesn't lead away from the one it was opened on.
 */
@Composable
fun ShowMeHowButton(guide: String, onMap: Boolean = false, from: String? = null) {
    val tour = LocalTour.current ?: return
    val start = { if (!tour.active) tour.start(FeatureGuides.steps(guide, from)) }
    if (onMap) {
        // A card-coloured circle, readable over the map like the screen's other buttons.
        Surface(
            shape = CircleShape,
            color = AppTheme.colors.card,
            border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
            shadowElevation = 4.dp,
        ) {
            IconButton(onClick = start) {
                Icon(
                    Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = GuideWords.of("Show me how"),
                    tint = AppTheme.colors.accent,
                )
            }
        }
    } else {
        IconButton(onClick = start) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = GuideWords.of("Show me how"), tint = AppTheme.colors.accent)
        }
    }
}
