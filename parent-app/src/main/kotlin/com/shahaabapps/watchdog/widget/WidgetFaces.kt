package com.shahaabapps.watchdog.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.toArgb
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor

/** A child's colours and character, as the app shows them, for the widgets' avatars and map pins. */
internal class WidgetFace(val colors: List<Int>, val picture: Bitmap?)

/**
 * The app gives each child a colour and a character by their place in the family
 * (or the parent's pick). Widgets run outside the app's screens, so the app writes
 * that here whenever it changes, and the widgets read it.
 */
internal object WidgetFaces {
    private const val PREFS = "widget_faces"
    private const val STATE = "widget_faces_state"
    private const val REDRAW = "redraw"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Stores every child's colour and character; true when something changed. */
    fun save(context: Context, colors: Map<String, ChildColor>, characters: Map<String, ChildCharacter>): Boolean {
        val wanted = colors.mapValues { (key, color) -> encode(color, characters[key]) }
        val p = prefs(context)
        if (p.all == wanted) return false
        p.edit().clear().apply { wanted.forEach { (key, value) -> putString(key, value) } }.apply()
        state(context).edit().putBoolean(REDRAW, true).apply()
        return true
    }

    private fun state(context: Context) = context.applicationContext.getSharedPreferences(STATE, Context.MODE_PRIVATE)

    /** True until the map pictures have been drawn again with the faces last saved. */
    fun redrawPending(context: Context): Boolean = state(context).getBoolean(REDRAW, false)

    fun redrawDone(context: Context) = state(context).edit().putBoolean(REDRAW, false).apply()

    fun of(context: Context, kidKey: String): WidgetFace? {
        val (color, character) = decode(prefs(context).getString(kidKey, null)) ?: return null
        val picture = character?.let { runCatching { BitmapFactory.decodeResource(context.resources, it.picture) }.getOrNull() }
        return WidgetFace(listOf(color.from(false).toArgb(), color.to(false).toArgb()), picture)
    }

    internal fun encode(color: ChildColor, character: ChildCharacter?): String = "${color.name}|${character?.name.orEmpty()}"

    internal fun decode(stored: String?): Pair<ChildColor, ChildCharacter?>? {
        val parts = stored?.split('|') ?: return null
        val color = ChildColor.entries.firstOrNull { it.name == parts.firstOrNull() } ?: return null
        return color to ChildCharacter.entries.firstOrNull { it.name == parts.getOrNull(1) }
    }
}
