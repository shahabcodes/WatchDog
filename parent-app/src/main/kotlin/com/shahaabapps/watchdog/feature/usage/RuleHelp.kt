package com.shahaabapps.watchdog.feature.usage

import com.shahaabapps.core.model.PictureCheck
import com.shahaabapps.core.ui.text.LockWords
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * The longer explanation of each part of an app's rule, shown from its "?" (or by
 * holding its tile). The page itself keeps to one short line per option.
 */
internal enum class RuleHelp(val title: String) {
    ACCESS(str(R.string.p_open)),
    SCREENSHOTS(str(R.string.p_screenshots)),
    LIMIT(str(R.string.p_time_a_day)),
    TIMES(str(R.string.py_hours)),
    FLOATING(str(R.string.py_no_floating_video)),
    PRIVATE(str(R.string.py_no_private_tabs)),
    PICTURES(str(R.string.p_check_pictures)),
    REMOVE(str(R.string.py_remove_every_rule_for_this_app)),
}

/** The one short line under a box's title. */
internal fun ruleHelpLine(help: RuleHelp, appLabel: String): String {
    val app = appLabel.ifBlank { str(R.string.pa_this_app) }
    return when (help) {
        RuleHelp.ACCESS -> str(R.string.p_whether_x_can_be_opened, app)
        RuleHelp.SCREENSHOTS -> str(R.string.p_taken_only_while_the_app_is_on)
        RuleHelp.LIMIT -> str(R.string.p_how_long_x_can_be_used_each_day, app)
        RuleHelp.TIMES -> str(R.string.p_when_x_can_be_used, app)
        RuleHelp.FLOATING -> str(R.string.p_closes_the_apps_small_floating)
        RuleHelp.PRIVATE -> str(R.string.p_turns_off_private_incognito)
        RuleHelp.PICTURES -> str(R.string.p_closes_the_app_if_an_explicit)
        RuleHelp.REMOVE -> str(R.string.p_back_to_no_rules)
    }
}

/** The full explanation, in paragraphs ([watchEverySeconds]: the screenshot rate picked). */
internal fun ruleHelpText(help: RuleHelp, watchEverySeconds: Int = DEFAULT_WATCH_SECONDS): List<String> = when (help) {
    RuleHelp.ACCESS -> listOf(
        str(R.string.p_open_can_be_used_within_any_daily),
        str(R.string.p_with_screenshots_x, supervisedDescription(watchEverySeconds)),
        str(R.string.p_not_open_cant_be_opened_at_all_its),
    )
    RuleHelp.SCREENSHOTS -> listOf(
        supervisedDescription(watchEverySeconds),
        str(R.string.p_screenshots_are_taken_only_while),
    )
    RuleHelp.LIMIT -> listOf(
        str(R.string.p_the_most_time_the_app_can_be_used),
        str(R.string.p_pick_no_limit_to_take_the_limit),
    )
    RuleHelp.TIMES -> listOf(
        str(R.string.p_only_allow_during_usable_only),
        str(R.string.p_block_during_off_during_these),
        str(R.string.p_times_can_cross_midnight_and_apply),
    )
    RuleHelp.FLOATING -> listOf(
        str(R.string.p_closes_the_small_video_window_this),
    )
    RuleHelp.PRIVATE -> listOf(
        str(R.string.p_close_when_the_screen_is_hidden),
        str(R.string.p_turns_off_private_incognito_2),
        str(R.string.p_use_it_for_browsers_only_video_and),
    )
    RuleHelp.PICTURES -> listOf(
        str(R.string.p_while_this_app_is_open_the_phone),
        str(R.string.p_it_can_miss_things_and_it_cant_see),
    ) + PictureCheck.LEVELS.map { (value, _) -> LockWords.level(value).let { "${it.first}: ${it.second}" } }
    RuleHelp.REMOVE -> listOf(
        str(R.string.p_clears_everything_set_for_this_app),
    )
}
