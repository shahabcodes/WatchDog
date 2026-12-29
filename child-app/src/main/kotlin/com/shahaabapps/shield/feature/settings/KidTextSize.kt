package com.shahaabapps.shield.feature.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * "Text size" in Settings: Normal or Large. It is kept on this phone only and changes
 * nothing but how big the words are drawn, on top of the phone's own text size.
 */
object KidTextSize {
    private const val PREFS = "kid_look"
    private const val KEY_LARGE = "large_text"

    /** How much larger "Large" draws every text: the same step as in the parents' app. */
    const val LARGE_SCALE = 1.15f

    private var loaded = false

    var large by mutableStateOf(false)
        private set

    /** Reads the saved choice once. */
    fun load(context: Context) {
        if (loaded) return
        large = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_LARGE, false)
        loaded = true
    }

    fun choose(context: Context, on: Boolean) {
        large = on
        loaded = true
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE, on).apply()
    }
}

/** Draws [content] with every text larger when "Large" is chosen in Settings. */
@Composable
fun KidTextScope(content: @Composable () -> Unit) {
    KidTextSize.load(LocalContext.current)
    val density = LocalDensity.current
    val scale = if (KidTextSize.large) KidTextSize.LARGE_SCALE else 1f
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale), content = content)
}
