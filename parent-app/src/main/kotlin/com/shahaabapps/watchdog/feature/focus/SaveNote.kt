package com.shahaabapps.watchdog.feature.focus

import com.shahaabapps.core.model.FocusWindow
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/**
 * What is said once a rule has been saved: [text] ("Bedtime is off for Leo") and, with [undo], a way
 * to take the change back. [undo] is only given where the earlier value can really be written back.
 */
class SaveNote(val text: String, val undo: (() -> Unit)? = null)

/** Plain "Saved", for a choice the design says no more about. */
internal fun savedNote(): SaveNote = SaveNote(str(R.string.pw_saved))

/**
 * Says how a save ended, at the foot of the page: [note] when it went through (nothing without one),
 * and that it didn't when it failed, whatever the change was. Returns the id of the note it put up
 * when that note offers Undo, so whoever does the undoing can take it down once it no longer can.
 */
internal fun tellSaved(saved: Boolean, note: SaveNote?): Long? {
    when {
        !saved -> OkToasts.show(str(R.string.p_that_didnt_go_through_try_again))
        note != null -> OkToasts.show(note.text, note.undo?.let { str(R.string.p_undo) }, note.undo)
    }
    return if (saved && note?.undo != null) OkToasts.now.value?.id else null
}

/** "Bedtime is on for Leo" / "School is off for Leo". */
internal fun switchedWords(name: String, on: Boolean, who: String): String =
    str(if (on) R.string.pw_x_is_on_for_x else R.string.pw_x_is_off_for_x, name, who.ifBlank { str(R.string.pb_your_child) })

/**
 * What to say after the window called [name] went from [before] to [after], or null when the design says
 * nothing (a day or an app changed). [undo] puts [before] back. It is not offered after switching the
 * window on: taking that back would switch it off, and switching off is always asked about first.
 */
internal fun windowNote(name: String, who: String, bedtime: Boolean, before: FocusWindow, after: FocusWindow, undo: () -> Unit): SaveNote? =
    when {
        before.enabled != after.enabled -> SaveNote(switchedWords(name, after.enabled, who), undo.takeIf { !after.enabled })
        before.startMinute == after.startMinute && before.endMinute == after.endMinute -> null
        // Only when bedtime starts moved, as a tap on "9 PM" does.
        bedtime && before.endMinute == after.endMinute -> SaveNote(str(R.string.pw_bedtime_is_x, shortClock(after.startMinute)), undo)
        else -> SaveNote(str(R.string.pw_x_from_x_to_x, name, shortClock(after.startMinute), shortClock(after.endMinute)), undo)
    }
