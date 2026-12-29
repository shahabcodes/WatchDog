package com.shahaabapps.shield.ui

import androidx.annotation.StringRes
import com.google.firebase.functions.FirebaseFunctionsException
import com.shahaabapps.core.firebase.OfflineException
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/**
 * The sentence for one reason the server refuses a call. [fact] is the number
 * the sentence names, if any: [one] is said when it is 1, [none] when the
 * server did not send it.
 */
internal class ErrorWords(
    @StringRes val text: Int,
    val fact: String? = null,
    @StringRes val one: Int? = null,
    @StringRes val none: Int? = null,
)

/**
 * Why the server refused, by the "reason" it sends in the error's details
 * (the functions folder; the list is checked in functions/test/push.test.js). Only
 * the reasons this app can meet are here.
 */
internal val serverErrors: Map<String, ErrorWords> = mapOf(
    "auth.signIn" to ErrorWords(R.string.ke_sign_in_required),
    "input.invalid" to ErrorWords(R.string.ke_request_not_valid),
    "rate.hour" to ErrorWords(R.string.ke_too_many_attempts_hour),
    "child.notLinked" to ErrorWords(R.string.ke_not_linked_to_child),
    "pairing.setUpFirst" to ErrorWords(R.string.ke_set_up_device_first),
    "pairing.cooloffAdd" to ErrorWords(R.string.ke_restored_parents_added_later),
    "pairing.requestExpired" to ErrorWords(R.string.ke_request_expired_scan_new_code),
    "pairing.requestGone" to ErrorWords(R.string.ke_request_no_longer_pending),
    "pairing.cooloffRemove" to ErrorWords(R.string.ke_restored_parent_removed_later),
    "pairing.removalExpired" to ErrorWords(R.string.ke_request_expired),
    "pin.wrong" to ErrorWords(
        R.string.ke_incorrect_pin_x_tries_left, "left", R.string.ke_incorrect_pin_1_try_left, R.string.kw_incorrect_pin,
    ),
    "pin.locked" to ErrorWords(R.string.ke_too_many_wrong_pins_x_minutes, "minutes", R.string.ke_too_many_wrong_pins_1_minute),
    "pin.notSetUp" to ErrorWords(R.string.ke_device_isnt_set_up),
    "pin.none" to ErrorWords(R.string.ke_no_removal_pin_set),
    "restore.nothingToFinish" to ErrorWords(R.string.ke_nothing_to_finish),
    "account.supervised" to ErrorWords(R.string.ke_phone_is_supervised),
    "account.reauth" to ErrorWords(R.string.ke_reauth_to_delete),
)

/**
 * What the server said went wrong, in this phone's language; null when the
 * error is not from the server or its reason is not known here (the caller then
 * shows the error's own message, as before).
 */
internal fun serverWords(error: Throwable?): String? =
    // No connection is said by the app, in its own language.
    if (error is OfflineException) {
        str(R.string.ke_no_internet)
    } else {
        ((error as? FirebaseFunctionsException)?.details as? Map<*, *>)?.let { serverWords(it) }
    }

/** The same, from the error's details. */
internal fun serverWords(details: Map<*, *>): String? {
    val words = serverErrors[details["reason"] as? String] ?: return null
    val fact = words.fact ?: return str(words.text)
    val value = details[fact]?.toString()?.takeIf { it.isNotBlank() }
    return when {
        value == null -> words.none?.let { str(it) }
        value == "1" && words.one != null -> str(words.one)
        else -> str(words.text, value)
    }
}
