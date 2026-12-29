package com.shahaabapps.core.ui.text

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * The apps' words, read from `strings.xml` in the language chosen in Settings
 * (or the phone's own when that is "Auto").
 *
 * [str] works anywhere, not only inside a composable, because much of the text is
 * put together in view models and plain functions. Only the words change with
 * the language: numbers are always passed in as text, so "15" stays "15".
 */
@SuppressLint("StaticFieldLeak") // only ever the application's own context, which lives as long as the app
object AppText {
    /** Follow the phone's language. */
    const val AUTO = ""
    const val ENGLISH = "en"
    const val ARABIC = "ar"

    private const val PREFS = "app_language"
    private const val KEY = "tag"

    @Volatile private var app: Context? = null
    @Volatile private var localized: Context? = null

    /** Call once from the Application, before any screen is drawn. */
    fun install(context: Context) {
        app = context.applicationContext ?: context
        refresh()
    }

    /** The saved choice: [AUTO], [ENGLISH] or [ARABIC]. */
    fun language(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, AUTO).orEmpty()

    /** Saves the choice. The caller restarts the app so every screen and cached word follows it. */
    @SuppressLint("ApplySharedPref") // written at once: the app restarts straight after
    fun setLanguage(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
        refresh()
    }

    /** For `Activity.attachBaseContext`: the same context, in the chosen language and direction. */
    @SuppressLint("AppBundleLocaleChanges") // the parent app keeps every language in its bundle (see its build file)
    fun wrap(base: Context): Context {
        val tag = language(base)
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    /** Call when the phone's own language may have changed. */
    fun refresh() {
        localized = app?.let(::wrap)
    }

    /** The phone's own locale, whatever language the app is shown in: its region decides things like the weekend. */
    fun regionLocale(): Locale = app?.resources?.configuration?.locales?.get(0) ?: Locale.getDefault()

    /** The locale the app's words are in: for day and month names. */
    fun locale(): Locale = localized?.resources?.configuration?.locales?.get(0) ?: Locale.ENGLISH

    /** A raw resource as text, or null where there are no resources (plain unit tests). */
    fun rawText(@RawRes id: Int): String? =
        runCatching { app?.resources?.openRawResource(id)?.bufferedReader()?.use { it.readText() } }.getOrNull()

    @Suppress("SpreadOperator")
    internal fun get(@StringRes id: Int, args: Array<out Any?>): String {
        val context = localized ?: return JvmStrings.get(id, args)
        // Arguments go in as text so a number is never redrawn in another script.
        return if (args.isEmpty()) context.getString(id) else context.getString(id, *args.map { it.toString() }.toTypedArray())
    }
}

/** The text for [id] in the app's language, with [args] put in place of %1$s, %2$s and so on. */
fun str(@StringRes id: Int, vararg args: Any?): String = AppText.get(id, args)
