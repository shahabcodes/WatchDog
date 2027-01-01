package com.shahaabapps.watchdog.messaging

import androidx.annotation.StringRes
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * The server's alerts, said in this phone's language. The server sends its own
 * English title and body (older apps show those) and, next to them, which alert
 * it is ("kind") and the facts its sentence needs. Anything not known here is
 * answered with null, and the caller shows the server's words as before.
 */
internal class AlertWords(
    @StringRes val title: Int,
    val titleFacts: List<String>,
    @StringRes val body: Int,
    val bodyFacts: List<String> = emptyList(),
    /** The body when several protections are listed. */
    @StringRes val bodyMany: Int? = null,
)

internal object ServerWords {
    private const val CHILD = "childName"
    private const val EMAIL = "email"
    private const val VERSION = "version"
    private const val WAS = "was"
    private const val GUARDS = "guards"

    /** Alerts sent through the server's notifyParents, by kind. */
    val alerts: Map<String, AlertWords> = mapOf(
        "ringStopped" to AlertWords(R.string.ps_x_stopped_the_ring, listOf(CHILD), R.string.ps_they_tapped_im_okay),
        "restored" to AlertWords(
            R.string.ps_x_okiddo_kids_was_restored, listOf(CHILD), R.string.ps_x_restored_x_on_reinstalled, listOf(EMAIL, CHILD),
        ),
        "restorePending" to AlertWords(
            R.string.ps_x_will_be_restored_in_x_minutes, listOf(CHILD, "minutes"),
            R.string.ps_x_is_restoring_x_cancel_it, listOf(EMAIL, CHILD),
        ),
        "restoreDone" to AlertWords(
            R.string.ps_x_okiddo_kids_was_restored, listOf(CHILD), R.string.ps_x_was_restored_on_reinstalled, listOf(CHILD),
        ),
        "restoreCancelled" to AlertWords(
            R.string.ps_restore_of_x_cancelled, listOf(CHILD), R.string.ps_x_cancelled_the_restore_of_x, listOf(EMAIL, CHILD),
        ),
        "phoneBack" to AlertWords(
            R.string.ps_x_phone_is_back, listOf(CHILD), R.string.ps_okiddo_kids_on_x_is_checking_in, listOf(CHILD),
        ),
        "notProtected" to AlertWords(
            R.string.ps_x_phone_isnt_fully_protected, listOf(CHILD),
            R.string.ps_on_x_phone_x_is_off, listOf(CHILD, GUARDS), R.string.ps_on_x_phone_x_are_off,
        ),
        "protectionChanged" to AlertWords(
            R.string.ps_protection_changed_on_x_phone, listOf(CHILD), R.string.ps_on_x_phone_x_open_okiddo, listOf(CHILD, GUARDS),
        ),
        "noContact" to AlertWords(
            R.string.ps_no_contact_with_x_phone, listOf(CHILD), R.string.ps_okiddo_kids_on_x_hasnt_checked_in, listOf(CHILD),
        ),
        "travelling" to AlertWords(
            R.string.ps_x_phone_is_on_x_time, listOf(CHILD, "zone"),
            R.string.ps_schedules_still_follow_x_time, listOf("homeZone", CHILD, "zone"),
        ),
        // A computer that said it was being switched off, and has been silent for three days.
        "computerOff" to AlertWords(R.string.pw_x_computer_hasnt_been_on, listOf(CHILD), R.string.pw_it_said_it_was_switched_off),
        "parentLinked" to AlertWords(
            R.string.ps_new_parent_linked_to_x, listOf(CHILD), R.string.ps_x_can_now_see_x, listOf(EMAIL, CHILD),
        ),
        "removalRequested" to AlertWords(
            R.string.ps_request_to_remove_a_parent_from_x, listOf(CHILD), R.string.ps_x_asked_to_remove_x, listOf(EMAIL, "target", CHILD),
        ),
        "removalApproved" to AlertWords(
            R.string.ps_a_parent_was_removed_from_x, listOf(CHILD), R.string.ps_x_no_longer_supervises_x, listOf(EMAIL, CHILD),
        ),
        "removalDeclined" to AlertWords(
            R.string.ps_parent_removal_declined_on_x_phone, listOf(CHILD), R.string.ps_x_stays_a_parent_of_x, listOf(EMAIL, CHILD),
        ),
        "appKeyChanged" to AlertWords(
            R.string.ps_okiddo_kids_signed_with_different_key, listOf(CHILD), R.string.ps_okiddo_kids_was_replaced, listOf(CHILD),
        ),
        "appOlder" to AlertWords(
            R.string.ps_okiddo_kids_went_back_to_older, listOf(CHILD), R.string.ps_okiddo_kids_went_from_x_back_to_x, listOf(WAS, VERSION),
        ),
        "appUpdated" to AlertWords(
            R.string.ps_okiddo_kids_was_updated_on_x_phone, listOf(CHILD),
            R.string.ps_now_version_x_same_restrictions, listOf(VERSION, WAS),
        ),
        "appUpdatedRules" to AlertWords(
            R.string.ps_okiddo_kids_was_updated_on_x_phone, listOf(CHILD),
            R.string.ps_now_version_x_changes_restrictions, listOf(VERSION, WAS),
        ),
    )

    /** The same alerts about a computer ("device" says so), where their words are a phone's. */
    private val onComputer: Map<String, AlertWords> = mapOf(
        "ringStopped" to AlertWords(R.string.ps_x_stopped_the_ring, listOf(CHILD), R.string.pw_they_answered_on_their_computer),
        "phoneBack" to AlertWords(R.string.pw_x_computer_is_back, listOf(CHILD), R.string.pw_it_is_checking_in, listOf(CHILD)),
        "notProtected" to AlertWords(
            R.string.pw_x_computer_isnt_fully_protected, listOf(CHILD), R.string.pw_x_account_is_an_administrator, listOf(CHILD),
        ),
        "protectionChanged" to AlertWords(
            R.string.pw_protection_changed_on_x_computer, listOf(CHILD), R.string.pw_on_x_computer_x_open_okiddo, listOf(CHILD, GUARDS),
        ),
        "noContact" to AlertWords(R.string.pw_no_contact_with_x_computer, listOf(CHILD), R.string.pw_it_hasnt_checked_in, listOf(CHILD)),
        "travelling" to AlertWords(
            R.string.pw_x_computer_is_on_x_time, listOf(CHILD, "zone"),
            R.string.ps_schedules_still_follow_x_time, listOf("homeZone", CHILD, "zone"),
        ),
        "appKeyChanged" to AlertWords(
            R.string.pw_okiddo_kids_signed_with_different_key, listOf(CHILD), R.string.pw_okiddo_kids_was_replaced, listOf(CHILD),
        ),
        "appOlder" to AlertWords(
            R.string.pw_okiddo_kids_went_back_to_older, listOf(CHILD), R.string.ps_okiddo_kids_went_from_x_back_to_x, listOf(WAS, VERSION),
        ),
        "appUpdated" to AlertWords(
            R.string.pw_okiddo_kids_was_updated_on_x_computer, listOf(CHILD),
            R.string.ps_now_version_x_same_restrictions, listOf(VERSION, WAS),
        ),
        "appUpdatedRules" to AlertWords(
            R.string.pw_okiddo_kids_was_updated_on_x_computer, listOf(CHILD),
            R.string.ps_now_version_x_changes_restrictions, listOf(VERSION, WAS),
        ),
    )

    private fun isComputer(data: Map<String, String>): Boolean = data["device"] == "computer"

    /** What changed, for each protection the "protectionChanged" alert can name. */
    val guardChanges: Map<String, Int> = mapOf(
        "accessibility" to R.string.ps_guard_accessibility_off,
        "usageAccess" to R.string.ps_guard_usage_off,
        "admin" to R.string.ps_guard_admin_off,
        "clockOk" to R.string.ps_guard_clock_changed,
        "gpsGenuine" to R.string.ps_guard_fake_gps,
        "adbOff" to R.string.ps_guard_usb_debugging_on,
        "parentKeysOk" to R.string.ps_guard_parent_key_changed,
    )

    /** The protections the "notProtected" reminder can name. */
    val guardNames: Map<String, Int> = mapOf(
        "admin" to R.string.ps_guard_admin,
        "accessibility" to R.string.ps_guard_accessibility,
        "usageAccess" to R.string.ps_guard_usage,
    )

    /** What the child added on their own phone, by the kind of restriction. */
    val childLocks: Map<String, Int> = mapOf(
        "APP_BLOCK" to R.string.ps_x_blocked_an_app,
        "APP_LIMIT" to R.string.ps_x_added_a_time_limit_to_an_app,
        "APP_HOURS" to R.string.ps_x_blocked_an_app_at_set_hours,
        "APP_ALLOWED_HOURS" to R.string.ps_x_allowed_an_app_only_at_set_hours,
        "APP_SUPERVISE" to R.string.ps_x_asked_you_to_supervise_an_app,
        "QUIET_TIME" to R.string.ps_x_added_a_quiet_time,
        "INSTALL_BLOCK" to R.string.ps_x_blocked_installing_an_app,
        "INSTALL_ALL" to R.string.ps_x_blocked_all_sideloaded_installs,
        "PROTECTION" to R.string.ps_x_turned_on_a_protection,
    )

    // The server's own English stand-ins for a missing name or email.
    private val noName = setOf("", "your child")
    private val noEmail: Map<String, Int> = mapOf(
        "" to R.string.ps_a_parent,
        "a parent" to R.string.ps_a_parent,
        "another parent" to R.string.ps_another_parent,
        "a parent account" to R.string.p_a_parent_account,
    )

    /** Title and body for an alert sent through notifyParents, or null to show the server's words. */
    fun alert(data: Map<String, String>): Pair<String, String>? {
        val words = onComputer[data["kind"]].takeIf { isComputer(data) } ?: alerts[data["kind"]] ?: return null
        val many = words.bodyMany != null && data[GUARDS].orEmpty().contains(',')
        val title = sentence(words.title, words.titleFacts, data) ?: return null
        val body = sentence(if (many) words.bodyMany ?: words.body else words.body, words.bodyFacts, data) ?: return null
        return title to body
    }

    /** Title and body for "the child added a restriction", or null to show the server's words. */
    fun childLock(data: Map<String, String>): Pair<String, String>? {
        val title = sentence(childLocks[data["kind"]] ?: return null, listOf(CHILD), data) ?: return null
        val body = if (isComputer(data)) R.string.pw_they_added_it_on_their_computer else R.string.ps_they_added_it_on_their_phone
        return title to str(body)
    }

    /** Title and body for "a new app was installed", or null to show the server's words. */
    fun newApp(data: Map<String, String>): Pair<String, String>? {
        if (!data.containsKey(CHILD) || !data.containsKey("label")) return null
        val label = data["label"].orEmpty().takeUnless { it == "An app" }?.let(::cleanPushLabel) ?: str(R.string.p_an_app)
        val words = if (isComputer(data)) R.string.pw_new_app_on_x_computer else R.string.ps_new_app_on_x_phone
        val title = sentence(words, listOf(CHILD), data) ?: return null
        return title to str(R.string.ps_x_was_just_installed, label)
    }

    /** The sentence [id] with its [facts] filled in from [data]; null when a fact is missing. */
    @Suppress("SpreadOperator") // the words take their facts as separate values
    private fun sentence(@StringRes id: Int, facts: List<String>, data: Map<String, String>): String? {
        val values = facts.map { fact(it, data) ?: return null }
        val text = str(id, *values.toTypedArray())
        // "your child's phone is back": a sentence that opens with the stand-in name still starts with a capital.
        val standIn = str(R.string.pa_your_child)
        return if (text.startsWith(standIn)) text.replaceFirstChar { it.titlecase() } else text
    }

    private fun fact(name: String, data: Map<String, String>): String? = when (name) {
        CHILD -> data[CHILD].orEmpty().trim().takeUnless { it.lowercase() in noName }?.let(::cleanPushLabel)
            ?: str(R.string.pa_your_child)
        EMAIL, "target" -> data[name].orEmpty().trim().let { raw ->
            noEmail[raw.lowercase()]?.let { str(it) } ?: cleanPushLabel(raw) ?: str(R.string.ps_a_parent)
        }
        VERSION -> versionName(data[VERSION], data["build"])
        WAS -> versionName(data["wasVersion"], data["wasBuild"])
        GUARDS -> guardList(data)
        else -> data[name]?.let(::cleanPushLabel)
    }

    /** "0.1.407", or "build 407" when the phone did not report a version name. */
    private fun versionName(version: String?, build: String?): String? =
        version?.let(::cleanPushLabel) ?: build?.let(::cleanPushLabel)?.let { str(R.string.ps_build_x, it) }

    /** The protections named in the alert, in words; null when one of them is not known here. */
    private fun guardList(data: Map<String, String>): String? {
        val table = if (data["kind"] == "notProtected") guardNames else guardChanges
        val keys = data[GUARDS].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (keys.isEmpty()) return null
        val words = keys.map { key ->
            val id = R.string.pw_guard_admin.takeIf { key == "admin" && isComputer(data) } ?: table[key] ?: return null
            str(id)
        }
        return words.reduce { all, next -> str(R.string.ps_x_then_x, all, next) }
    }
}
