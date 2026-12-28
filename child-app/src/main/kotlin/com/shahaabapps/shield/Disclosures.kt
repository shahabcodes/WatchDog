package com.shahaabapps.shield

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.shahaabapps.core.ui.components.ConfirmDialog

/**
 * What Shield collects through a sensitive permission and what it is used for,
 * shown and agreed to before Android's own permission screen opens (Google
 * Play's "prominent disclosure"). Agreed once per permission on this phone.
 */
object Disclosures {

    enum class Kind(val title: String, val body: String) {
        ACCESSIBILITY(
            "Okiddo Kids and Accessibility",
            "Okiddo Kids uses Android's Accessibility service to see which app or screen is in front. It uses this to " +
                "close apps and settings a parent has blocked and, for apps a parent supervises or when they ask, " +
                "to take a picture of the screen. Which blocked apps were opened, and those pictures, are sent " +
                "encrypted to the parent's Okiddo app. Okiddo Kids never records what you type.",
        ),
        USAGE(
            "Okiddo Kids and app usage",
            "Okiddo Kids reads which apps are used on this phone and for how long. It uses this to apply daily limits " +
                "and set hours, and sends the screen time and the list of installed apps to the parent's Okiddo app.",
        ),
        LOCATION(
            "Okiddo Kids and location",
            "Okiddo Kids collects this phone's location, even when the app is closed or not in use. It uses this to show " +
                "the parent where the phone is, keep a history of places and travel, and alert them when it enters " +
                "or leaves places they set. The location is sent to the parent's Okiddo app.",
        ),
    }

    private const val PREFS = "disclosures"

    /** The disclosure a permission (PermissionNavigator's names) needs first, if any. */
    fun kindFor(permission: String): Kind? = when (permission) {
        "accessibility" -> Kind.ACCESSIBILITY
        "usageAccess" -> Kind.USAGE
        "location", "backgroundLocation" -> Kind.LOCATION
        else -> null
    }

    fun agreed(context: Context, kind: Kind): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(kind.name, false)

    fun agree(context: Context, kind: Kind) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(kind.name, true).apply()
    }
}

/**
 * Returns `ask(kind) { open the permission }`: the first time, the disclosure is
 * shown and the permission opens only after "Agree".
 */
@Composable
fun rememberDisclosureGate(): (Disclosures.Kind, () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Pair<Disclosures.Kind, () -> Unit>?>(null) }
    pending?.let { (kind, then) ->
        ConfirmDialog(
            title = kind.title,
            message = kind.body,
            confirmText = "Agree",
            cancelText = "Not now",
            destructive = false,
            onConfirm = {
                Disclosures.agree(context, kind)
                pending = null
                then()
            },
            onDismiss = { pending = null },
        )
    }
    return { kind, then -> if (Disclosures.agreed(context, kind)) then() else pending = kind to then }
}
