package com.shahaabapps.shield

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.shield.ui.PageButton
import com.shahaabapps.shield.ui.PageButtonKind

/**
 * What Shield collects through a sensitive permission and what it is used for,
 * shown and agreed to before Android's own permission screen opens (Google
 * Play's "prominent disclosure"). Agreed once per permission on this phone.
 */
object Disclosures {

    // The words are read each time they are shown: the language can change while the app runs.
    // [closing]: the text ends in a sentence of its own that the sheet sets in bold.
    enum class Kind(@StringRes private val titleRes: Int, @StringRes private val bodyRes: Int, val closing: Boolean) {
        ACCESSIBILITY(
            R.string.k_okiddo_kids_and_accessibility,
            R.string.k_okiddo_kids_uses_androids,
            closing = true,
        ),
        USAGE(
            R.string.k_okiddo_kids_and_app_usage,
            R.string.k_okiddo_kids_reads_which_apps_are,
            closing = false,
        ),
        LOCATION(
            R.string.k_okiddo_kids_and_location,
            R.string.k_okiddo_kids_collects_this_phones,
            closing = true,
        ),
        ;

        val title: String get() = str(titleRes)
        val body: String get() = str(bodyRes)
    }

    /**
     * A disclosure's words as the sheet lays them out: the first sentence, the
     * sentences after it as a list, and the [last] one in bold. Only where the
     * text is cut differs from [Kind.body]; every word and its order stay.
     */
    data class Parts(val lead: String, val points: List<String>, val last: String?) {
        /** The sentences in order, as one text again. */
        val whole: String get() = (listOf(lead) + points + listOfNotNull(last)).joinToString(" ")
    }

    private val SENTENCE_END = Regex("(?<=[.!?\u061F])\\s+")

    /** [body] cut at its sentences. With [closing] (and a sentence to spare) the last one stands alone. */
    fun parts(body: String, closing: Boolean): Parts {
        val sentences = body.trim().split(SENTENCE_END).filter { it.isNotBlank() }
        val alone = closing && sentences.size > 2
        return Parts(
            lead = sentences.firstOrNull().orEmpty(),
            points = sentences.drop(1).let { if (alone) it.dropLast(1) else it },
            last = if (alone) sentences.last() else null,
        )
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
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 30.dp),
        ) {
            if (kind != null) {
                Spacer(Modifier.height(2.dp))
                DisclosureBadge(kind)
                Spacer(Modifier.height(12.dp))
            }
            Text(
                title,
                style = OkType.sheetTitle.copy(letterSpacing = SHEET_TITLE_TRACKING.em),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))
            if (kind != null) DisclosureWords(Disclosures.parts(body, kind.closing)) else DisclosureLead(body)
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                content = buttons,
            )
        }
    }
}

@Composable
private fun DisclosureLead(text: String) {
    Text(text, style = OkType.body, color = AppTheme.colors.secondaryLabel)
}

/** The words of a disclosure: the first sentence in grey, the rest as a list with amber marks, the last in bold. */
@Composable
private fun DisclosureWords(parts: Disclosures.Parts) {
    DisclosureLead(parts.lead)
    if (parts.points.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            parts.points.forEach { point ->
                Row {
                    // A 9 dp amber diamond, 5 dp in and 7 dp down; the words start 26 dp in.
                    Box(
                        Modifier
                            .padding(start = 5.dp, top = 7.dp, end = 12.dp)
                            .size(9.dp)
                            .rotate(DIAMOND_TURN)
                            .background(POINT_MARK),
                    )
                    Text(
                        point,
                        style = OkType.body.copy(fontSize = 15.5.sp, lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    parts.last?.let {
        Spacer(Modifier.height(16.dp))
        Text(it, style = OkType.body.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}

/** One of a disclosure sheet's buttons: blue when [filled], soft grey-blue otherwise. [share] is its part of the row. */
@Composable
fun RowScope.DisclosureButton(text: String, filled: Boolean, onClick: () -> Unit, share: Float = 1f) {
    PageButton(
        text = text,
        kind = if (filled) PageButtonKind.Primary else PageButtonKind.Soft,
        modifier = Modifier.weight(share).fillMaxHeight(),
        onClick = onClick,
    )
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

private const val SHEET_TITLE_TRACKING = -0.03
private const val DIAMOND_TURN = 45f
private val POINT_MARK = Color(0xFFFFC23D)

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
