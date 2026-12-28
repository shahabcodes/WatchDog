package com.shahaabapps.shield

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.text.str

/**
 * What Shield collects through a sensitive permission and what it is used for,
 * shown and agreed to before Android's own permission screen opens (Google
 * Play's "prominent disclosure"). Agreed once per permission on this phone.
 */
object Disclosures {

    enum class Kind(val title: String, val body: String) {
        ACCESSIBILITY(
            str(R.string.k_okiddo_kids_and_accessibility),
            str(R.string.k_okiddo_kids_uses_androids),
        ),
        USAGE(
            str(R.string.k_okiddo_kids_and_app_usage),
            str(R.string.k_okiddo_kids_reads_which_apps_are),
        ),
        LOCATION(
            str(R.string.k_okiddo_kids_and_location),
            str(R.string.k_okiddo_kids_collects_this_phones),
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
            confirmText = str(R.string.k_agree),
            cancelText = str(R.string.k_not_now),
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
