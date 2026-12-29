package com.shahaabapps.shield

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes

/**
 * What Shield collects through a sensitive permission and what it is used for,
 * shown and agreed to before Android's own permission screen opens (Google
 * Play's "prominent disclosure"). Agreed once per permission on this phone.
 */
object Disclosures {

    // The words are read each time they are shown: the language can change while the app runs.
    enum class Kind(@StringRes private val titleRes: Int, @StringRes private val bodyRes: Int) {
        ACCESSIBILITY(
            R.string.k_okiddo_kids_and_accessibility,
            R.string.k_okiddo_kids_uses_androids,
        ),
        USAGE(
            R.string.k_okiddo_kids_and_app_usage,
            R.string.k_okiddo_kids_reads_which_apps_are,
        ),
        LOCATION(
            R.string.k_okiddo_kids_and_location,
            R.string.k_okiddo_kids_collects_this_phones,
        ),
        ;

        val title: String get() = str(titleRes)
        val body: String get() = str(bodyRes)
    }

    private const val PREFS = "disclosures"

    /** The disclosure these words belong to, for a "Why" row that only carries the words. */
    fun kindOfTitle(title: String): Kind? = Kind.entries.firstOrNull { it.title == title }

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
        DisclosureSheet(kind.title, kind.body, onDismiss = { pending = null }, kind = kind) {
            DisclosureButton(str(R.string.k_not_now), filled = false, onClick = { pending = null })
            DisclosureButton(
                str(R.string.k_agree),
                filled = true,
                share = AGREE_SHARE,
                onClick = {
                    Disclosures.agree(context, kind)
                    pending = null
                    then()
                },
            )
        }
    }
    return { kind, then -> if (Disclosures.agreed(context, kind)) then() else pending = kind to then }
}

/**
 * A disclosure as a sheet rising from the bottom: its picture, its name, the
 * words, then [buttons] side by side ("Not now" and "Agree", or one "Close").
 * Closing it by a drag, a tap outside or Back agrees to nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisclosureSheet(
    title: String,
    body: String,
    onDismiss: () -> Unit,
    kind: Disclosures.Kind? = Disclosures.kindOfTitle(title),
    buttons: @Composable RowScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = Shapes.sheet,
        containerColor = AppTheme.colors.card,
        scrimColor = SHEET_SCRIM,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 15.dp)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(AppTheme.colors.strongLine),
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 30.dp),
        ) {
            if (kind != null) DisclosureBadge(kind)
            Text(
                title,
                style = OkType.sheetTitle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(body, style = OkType.body, color = AppTheme.colors.secondaryLabel)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                content = buttons,
            )
        }
    }
}

/** One of a disclosure sheet's buttons: blue when [filled], soft grey-blue otherwise. [share] is its part of the row. */
@Composable
fun RowScope.DisclosureButton(text: String, filled: Boolean, onClick: () -> Unit, share: Float = 1f) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(share)
            .fillMaxHeight()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (filled) AppTheme.colors.primary else AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Text(
            text,
            style = OkType.button.copy(fontSize = 17.sp),
            color = if (filled) AppTheme.colors.onPrimary else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** The permission's picture in a tinted square: green for what protects, blue for the clock. */
@Composable
private fun DisclosureBadge(kind: Disclosures.Kind) {
    val dark = AppTheme.colors.dark
    val icon: ImageVector
    val fill: Color
    val ink: Color
    when (kind) {
        Disclosures.Kind.ACCESSIBILITY, Disclosures.Kind.LOCATION -> {
            icon = if (kind == Disclosures.Kind.LOCATION) OkIcons.Map else OkIcons.Shield
            fill = if (dark) GREEN_FILL_DARK else GREEN_FILL
            ink = if (dark) GREEN_INK_DARK else GREEN_INK
        }
        Disclosures.Kind.USAGE -> {
            icon = OkIcons.Clock
            fill = if (dark) BLUE_FILL_DARK else BLUE_FILL
            ink = if (dark) BLUE_INK_DARK else BLUE_INK
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(fill),
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(42.dp))
    }
}

/** "Agree" is wider than "Not now": 1.55 parts to 1. */
private const val AGREE_SHARE = 1.55f

/** Behind the sheet the page dims to navy, as under the app's other sheets. */
private val SHEET_SCRIM = Color(0x8014213D)
private val GREEN_FILL = Color(0xFFDBF6EC)
private val GREEN_INK = Color(0xFF0C8F72)
private val GREEN_FILL_DARK = Color(0xFF17443F)
private val GREEN_INK_DARK = Color(0xFF5FD9B6)
private val BLUE_FILL = Color(0xFFE3EEFF)
private val BLUE_INK = Color(0xFF2468EE)
private val BLUE_FILL_DARK = Color(0xFF1D3566)
private val BLUE_INK_DARK = Color(0xFF86B4FF)
