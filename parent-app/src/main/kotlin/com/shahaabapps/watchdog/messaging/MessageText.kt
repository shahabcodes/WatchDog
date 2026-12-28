package com.shahaabapps.watchdog.messaging

import com.shahaabapps.core.model.HomeMessageKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** A child's message home in words: "I'm on my way". */
fun homeMessageText(kind: HomeMessageKind): String = when (kind) {
    HomeMessageKind.HERE -> str(R.string.msg_here)
    HomeMessageKind.ON_MY_WAY -> str(R.string.msg_on_my_way)
    HomeMessageKind.CALL_ME -> str(R.string.msg_call_me)
    HomeMessageKind.PICK_ME_UP -> str(R.string.msg_pick_me_up)
    HomeMessageKind.HOMEWORK_DONE -> str(R.string.msg_homework_done)
    HomeMessageKind.HELP -> str(R.string.msg_asked_for_help)
}

/** Title and text of the notification for a message home: ("Leo sent a message", "I'm on my way"). */
fun homeMessagePush(childName: String, kind: HomeMessageKind): Pair<String, String> =
    if (kind == HomeMessageKind.HELP) {
        str(R.string.msg_needs_help, childName) to str(R.string.msg_needs_help_body, childName)
    } else {
        str(R.string.msg_sent_a_message, childName) to homeMessageText(kind)
    }
