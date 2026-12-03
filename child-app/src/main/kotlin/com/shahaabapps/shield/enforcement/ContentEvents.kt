package com.shahaabapps.shield.enforcement

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Turns content-change events on only while a guard needs them (they're frequent
 * everywhere else). Several guards can ask; the events stay on while any does,
 * so one guard switching them off doesn't blind another.
 */
internal class ContentEvents(private val service: AccessibilityService) {
    private val wanted = mutableSetOf<String>()
    private var on = false

    fun want(who: String, want: Boolean) {
        if (want) wanted += who else wanted -= who
        val next = wanted.isNotEmpty()
        if (next == on) return
        val info = runCatching { service.serviceInfo }.getOrNull() ?: return
        info.eventTypes = if (next) {
            info.eventTypes or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        } else {
            info.eventTypes and AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED.inv()
        }
        runCatching { service.serviceInfo = info }.onSuccess { on = next }
    }
}
