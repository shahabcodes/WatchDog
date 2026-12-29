package com.shahaabapps.watchdog.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.shahaabapps.core.model.IsoDays
import com.shahaabapps.core.ui.text.AppText

/** Which two days are the weekend. Auto follows the phone's region. */
enum class WeekendChoice { AUTO, FRI_SAT, SAT_SUN }

private val FRI_SAT = setOf(IsoDays.FRIDAY, IsoDays.SATURDAY)
private val SAT_SUN = setOf(IsoDays.SATURDAY, IsoDays.SUNDAY)
private val ALL_DAYS = (IsoDays.MONDAY..IsoDays.SUNDAY).toSet()

/** The weekend's days (1 = Monday) for [choice]; [fridayRegion] says whether the phone's region rests on Friday. */
internal fun weekendDays(choice: WeekendChoice, fridayRegion: Boolean): Set<Int> = when (choice) {
    WeekendChoice.FRI_SAT -> FRI_SAT
    WeekendChoice.SAT_SUN -> SAT_SUN
    WeekendChoice.AUTO -> if (fridayRegion) FRI_SAT else SAT_SUN
}

/**
 * Two choices from Settings that live on this phone only: larger text, and which
 * days are the weekend. Both apply at once, with no restart.
 */
object AppLook {
    private const val PREFS = "app_look"
    private const val KEY_LARGE = "large_text"
    private const val KEY_WEEKEND = "weekend"

    /** How much larger "Large" draws every text. */
    const val LARGE_SCALE = 1.15f

    var largeText by mutableStateOf(false)
        private set
    var weekend by mutableStateOf(WeekendChoice.AUTO)
        private set

    /** Call once from the Application. */
    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        largeText = prefs.getBoolean(KEY_LARGE, false)
        weekend = runCatching { WeekendChoice.valueOf(prefs.getString(KEY_WEEKEND, null).orEmpty()) }.getOrDefault(WeekendChoice.AUTO)
    }

    fun chooseLargeText(context: Context, on: Boolean) {
        largeText = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_LARGE, on).apply()
    }

    fun chooseWeekend(context: Context, choice: WeekendChoice) {
        weekend = choice
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_WEEKEND, choice.name).apply()
    }

    /** The weekend's days, 1 = Monday. */
    fun weekendDays(): Set<Int> = weekendDays(weekend, fridayRegion())

    /** The days that are not the weekend: when school is, unless the parent picks other days. */
    fun schoolDays(): Set<Int> = ALL_DAYS - weekendDays()

    /** True where the week's rest starts on Friday, by the phone's region. False when that cannot be read. */
    private fun fridayRegion(): Boolean = runCatching {
        val calendar = android.icu.util.Calendar.getInstance(AppText.regionLocale())
        calendar.weekData.weekendOnset == android.icu.util.Calendar.FRIDAY
    }.getOrDefault(false)
}

/** Draws [content] with every text [AppLook.LARGE_SCALE] larger when "Large" is chosen, on top of the phone's own text size. */
@Composable
fun LargeTextScope(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scale = if (AppLook.largeText) AppLook.LARGE_SCALE else 1f
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale), content = content)
}
