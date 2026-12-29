package com.shahaabapps.core.ui.text

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.icu.text.MessageFormat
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
        val texts = args.map { it.toString() }
        val raw = context.getString(id)
        return when {
            raw.startsWith(COUNTED) -> counted(raw.substring(COUNTED.length), texts)
            args.isEmpty() -> raw
            else -> context.getString(id, *texts.toTypedArray())
        }
    }

    /**
     * A sentence whose words change with a count, as Arabic needs ("جهازان", "3 أجهزة",
     * "11 جهازاً"). The translation starts with [COUNTED] and picks a form with
     * `{0, plural, …}`; it shows the values as `{10}`, `{11}` and so on, which are the
     * same arguments as text, so the digits stay as they were passed in.
     */
    private fun counted(pattern: String, texts: List<String>): String {
        val values = arrayOfNulls<Any>(2 * SHOWN_FROM)
        for (i in 0 until SHOWN_FROM) {
            val text = texts.getOrNull(i).orEmpty()
            // Not a whole number: the form for large numbers is the plain one.
            values[i] = text.toLongOrNull() ?: PLAIN_FORM
            values[SHOWN_FROM + i] = text
        }
        return MessageFormat(pattern, locale()).format(values)
    }

    private const val COUNTED = "icu:"
    private const val SHOWN_FROM = 10
    private const val PLAIN_FORM = 100L
}

/** The text for [id] in the app's language, with [args] put in place of %1$s, %2$s and so on. */
fun str(@StringRes id: Int, vararg args: Any?): String = AppText.get(id, args)
