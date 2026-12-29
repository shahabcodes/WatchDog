package com.shahaabapps.shield.feature.settings

import android.app.NotificationManager
import android.content.Context
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R

/**
 * Says the notification channels' names in the app's language straight after it
 * is changed. Only channels the phone already has are touched, and only their
 * name and description: Android keeps everything else, the user's choices too.
 * Each notifier names its own channel again when it next shows something.
 */
internal object ChannelNames {
    private class Words(val name: Int, val about: Int?)

    private val channels = mapOf(
        "protection_setup" to Words(R.string.kw_protection_setup, R.string.kw_protection_setup_about),
        "rule_changes" to Words(R.string.kw_rule_changes, R.string.kw_rule_changes_about),
        "ask_answers" to Words(R.string.k_answers_to_your_asks, R.string.k_when_your_parent_answers_something),
        "install_guard" to Words(R.string.kx_install_guard, R.string.kx_tells_you_when_a_blocked_install),
        "geofence_sync" to Words(R.string.k_supervision, null),
        "ring_device" to Words(R.string.k_ring_device, R.string.k_alerts_when_a_parent_rings_this),
        "permission_requests" to Words(R.string.k_permission_requests, R.string.k_prompts_from_your_family_to_turn),
    )

    fun refresh(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        channels.forEach { (id, words) ->
            val channel = runCatching { manager.getNotificationChannel(id) }.getOrNull() ?: return@forEach
            channel.name = str(words.name)
            words.about?.let { channel.description = str(it) }
            runCatching { manager.createNotificationChannel(channel) }
        }
    }
}
