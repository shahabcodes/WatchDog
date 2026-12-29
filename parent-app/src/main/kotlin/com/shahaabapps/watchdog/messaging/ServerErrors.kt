package com.shahaabapps.watchdog.messaging

import androidx.annotation.StringRes
import com.google.firebase.functions.FirebaseFunctionsException
import com.shahaabapps.core.firebase.OfflineException
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** The sentence for one reason the server refuses a call, and the facts it fills in. */
internal class ErrorWords(@StringRes val text: Int, val facts: List<String> = emptyList())

/**
 * Why the server refused, by the "reason" it sends in the error's details
 * (the functions folder; the list is checked in functions/test/push.test.js). Reasons
 * only Okiddo Kids can meet are not here.
 */
internal val serverErrors: Map<String, ErrorWords> = mapOf(
    "auth.signIn" to ErrorWords(R.string.ps_err_sign_in_required),
    "auth.parentAccount" to ErrorWords(R.string.ps_err_parent_account),
    "child.notLinked" to ErrorWords(R.string.ps_err_not_linked_to_child),
    "rate.hour" to ErrorWords(R.string.ps_err_too_many_attempts_hour),
    "input.invalid" to ErrorWords(R.string.ps_err_request_not_valid),
    "EMAIL_NOT_VERIFIED" to ErrorWords(R.string.ps_err_verify_email_first),
    "account.reauth" to ErrorWords(R.string.ps_err_reauth_to_delete),
    "diag.notAllowed" to ErrorWords(R.string.ps_err_diag_not_allowed),
    "pairing.setUpFirst" to ErrorWords(R.string.ps_err_set_up_device_first),
    "pairing.codeLength" to ErrorWords(R.string.ps_err_enter_8_character_code),
    "pairing.codeWrong" to ErrorWords(R.string.ps_err_code_wrong_or_expired),
    "pairing.childGone" to ErrorWords(R.string.ps_err_child_device_gone),
    "pairing.removeSelf" to ErrorWords(R.string.ps_err_remove_child_instead),
    "pairing.notAParent" to ErrorWords(R.string.ps_err_not_a_parent_of_child),
    "restore.samePhone" to ErrorWords(R.string.ps_err_restore_same_phone),
    "restore.childNotFound" to ErrorWords(R.string.ps_err_restore_child_not_found),
    "restore.phoneNotFound" to ErrorWords(R.string.ps_err_restore_phone_not_found),
    "restore.alreadySetUp" to ErrorWords(R.string.ps_err_restore_already_set_up),
    "restore.stillRunning" to ErrorWords(R.string.ps_err_restore_still_running),
    "restore.codeWrong" to ErrorWords(R.string.ps_err_restore_code_wrong),
    "kids.pickTwo" to ErrorWords(R.string.ps_err_pick_two_phones),
    "kids.tooMany" to ErrorWords(R.string.ps_err_up_to_x_phones, listOf("max")),
    "kids.onePhoneNotFound" to ErrorWords(R.string.ps_err_one_phone_not_found),
    "kids.notLinkedAll" to ErrorWords(R.string.ps_err_not_linked_to_every_phone),
    "kids.differentParents" to ErrorWords(R.string.ps_err_phones_have_different_parents),
    "kids.phoneNotFound" to ErrorWords(R.string.ps_err_phone_not_found),
    "kids.phoneNotLinked" to ErrorWords(R.string.ps_err_not_linked_to_phone),
    "kids.nameMissing" to ErrorWords(R.string.ps_err_enter_a_name),
    "kids.childNotFound" to ErrorWords(R.string.ps_err_child_not_found),
    "pin.format" to ErrorWords(R.string.ps_err_pin_15_to_20_digits),
    "mfa.reauth" to ErrorWords(R.string.ps_err_confirm_password_then_retry),
    "mfa.notOn" to ErrorWords(R.string.ps_err_turn_on_two_factor_first),
    "mfa.tooManyNow" to ErrorWords(R.string.ps_err_too_many_attempts_wait),
    "mfa.disabled" to ErrorWords(R.string.ps_err_account_disabled),
    "mfa.wrong" to ErrorWords(R.string.ps_err_wrong_password_or_backup_code),
    "mfa.checkFailed" to ErrorWords(R.string.ps_err_couldnt_check_password),
    "mfa.notOnSignIn" to ErrorWords(R.string.ps_err_two_factor_not_on),
    "mfa.mismatch" to ErrorWords(R.string.ps_err_account_mismatch),
    "mfa.fieldsMissing" to ErrorWords(R.string.ps_err_enter_email_password_code),
    "mfa.otherAccount" to ErrorWords(R.string.ps_err_code_for_other_account),
    "mfa.locked" to ErrorWords(R.string.ps_err_too_many_wrong_backup_codes, listOf("minutes")),
    "mfa.noCodes" to ErrorWords(R.string.ps_err_no_backup_codes),
    "mfa.turnOffFailed" to ErrorWords(R.string.ps_err_couldnt_turn_off_two_factor),
)

/**
 * What the server said went wrong, in this phone's language; null when the
 * error is not from the server or its reason is not known here (the caller then
 * shows the error's own message, as before).
 */
internal fun serverWords(error: Throwable?): String? =
    // No connection is said by the app, in its own language.
    if (error is OfflineException) {
        str(R.string.ps_no_internet)
    } else {
        ((error as? FirebaseFunctionsException)?.details as? Map<*, *>)?.let { serverWords(it) }
    }

/** The same, from the error's details. */
@Suppress("SpreadOperator") // the words take their facts as separate values
internal fun serverWords(details: Map<*, *>): String? {
    val words = serverErrors[details["reason"] as? String] ?: return null
    val values = words.facts.map { fact -> details[fact]?.toString()?.takeIf { it.isNotBlank() } ?: return null }
    return str(words.text, *values.toTypedArray())
}
