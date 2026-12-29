package com.shahaabapps.shield.enforcement

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.shield.R

/** An app the child can open right now, for a closed screen: its name and "Open" or "31m left". */
internal data class OpenApp(val packageName: String, val label: String, val line: String)

/**
 * "Still open for you" on a closed screen. The list is Shield's own block
 * decision asked for every app, so nothing is shown as open that Shield would
 * close. Only words and pictures: it opens nothing and changes no rule.
 */
internal object StillOpen {
    /** How many apps the card shows. */
    const val MAX = 4

    /** Set by the enforcement service while it runs; null when it isn't running (the card then stays away). */
    @Volatile var source: ((except: String) -> List<OpenApp>)? = null

    /** Under an app's name: what is left of its time today, or "Open" when it has no limit. */
    fun line(leftMinutes: Int?): String =
        if (leftMinutes != null && leftMinutes > 0) str(R.string.kw_x_m_left, leftMinutes) else str(R.string.k_open)

    /** The apps to show: the ones used most today first (those are the child's own), then by name. */
    fun pick(open: List<Pair<OpenApp, Int>>): List<OpenApp> =
        open.sortedWith(compareByDescending<Pair<OpenApp, Int>> { it.second }.thenBy { it.first.label.lowercase() })
            .take(MAX)
            .map { it.first }
}

/** The card: a title and up to [StillOpen.MAX] apps side by side, each with its picture, name and line. Always white. */
@Composable
internal fun StillOpenCard(apps: List<OpenApp>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, shape, ambientColor = CARD_SHADOW, spotColor = CARD_SHADOW)
            .clip(shape)
            .background(Color.White)
            .padding(start = 12.dp, end = 12.dp, top = 17.dp, bottom = 18.dp),
    ) {
        Text(
            str(R.string.kw_still_open_for_you),
            color = CARD_INK,
            fontWeight = OkWeight.Title,
            fontSize = 18.sp,
            style = LocalTextStyle.current.tracked(CARD_TRACKING),
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 13.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            apps.take(StillOpen.MAX).forEach { app ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppPicture(app.packageName)
                    Text(
                        app.label,
                        color = CARD_INK,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 17.sp,
                        style = LocalTextStyle.current.tracked(CARD_TRACKING),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 7.dp),
                    )
                    Text(
                        app.line,
                        color = CARD_SECOND_INK,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // Fewer than four: the ones there keep their size instead of stretching.
            repeat(StillOpen.MAX - apps.size.coerceAtMost(StillOpen.MAX)) { Box(Modifier.weight(1f)) }
        }
    }
}

/** An installed app's own picture, or null when it has none to show (or [packageName] is blank). Only read, never opened. */
@Composable
internal fun rememberAppPicture(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        if (packageName.isBlank()) {
            null
        } else {
            runCatching<Drawable> { context.packageManager.getApplicationIcon(packageName) }
                .mapCatching { it.toBitmap(ICON_PX, ICON_PX).asImageBitmap() }
                .getOrNull()
        }
    }
}

@Composable
private fun AppPicture(packageName: String) {
    val picture = rememberAppPicture(packageName)
    if (picture != null) {
        Image(picture, contentDescription = null, modifier = Modifier.size(62.dp).clip(RoundedCornerShape(19.dp)))
    } else {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(19.dp)).background(Color(0xFFE3EEFF)))
    }
}

private val CARD_INK = Color(0xFF14213D)
private val CARD_SECOND_INK = Color(0xFF5B6780)
private val CARD_SHADOW = Color(0xFF14285A)

/** The card's title and the app names are drawn a little tighter, as a share of their size. */
private const val CARD_TRACKING = -0.02f

private const val ICON_PX = 198
