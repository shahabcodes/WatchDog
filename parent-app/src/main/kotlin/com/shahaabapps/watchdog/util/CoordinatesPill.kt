package com.shahaabapps.watchdog.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import java.util.Locale

/** "37.77493, -122.41942": five decimal places, about a metre. */
internal fun coordinatesText(lat: Double, lng: Double): String = String.format(Locale.US, "%.5f, %.5f", lat, lng)

/** The Google Maps link for a point: opens the Maps app when it's installed, the browser otherwise. */
internal fun googleMapsUrl(lat: Double, lng: Double): String =
    String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.5f,%.5f", lat, lng)

private fun openInGoogleMaps(context: Context, lat: Double, lng: Double) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(googleMapsUrl(lat, lng))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, str(R.string.p_no_app_can_open_maps_on_this_phone), Toast.LENGTH_SHORT).show() }
}

/** The smallest height a finger can reliably hit. */
private val MIN_TOUCH = 48.dp
private val FLAT_TEXT = 14.5.sp
private const val ON_MAP_FILL = 0.18f
private const val ON_MAP_EDGE = 0.4f

/**
 * A point's latitude and longitude as a small pill. A tap opens it in Google
 * Maps; holding copies the numbers. [onMap]: drawn over a map picture under a
 * dark scrim (white on glass); otherwise a raised pill in the app's colours.
 * [flat]: plain text inside a card, with no pill of its own.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CoordinatesPill(lat: Double, lng: Double, onMap: Boolean, modifier: Modifier = Modifier, flat: Boolean = false) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val text = coordinatesText(lat, lng)
    val open = { openInGoogleMaps(context, lat, lng) }
    // Inside a card the numbers are a quiet grey line, as the design draws them; a pill of its own keeps its colour.
    val content = when {
        onMap -> Color.White
        flat -> AppTheme.colors.secondaryLabel
        else -> AppTheme.colors.accent
    }
    // The touch area is taller than the pill it holds.
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .heightIn(min = MIN_TOUCH)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = open,
                onLongClick = {
                    clipboard.setText(AnnotatedString(text))
                    // Android 13 and later show their own "copied" note.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(context, str(R.string.p_coordinates_copied), Toast.LENGTH_SHORT).show()
                    }
                },
            )
            .clearAndSetSemantics {
                contentDescription = str(R.string.p_coordinates_x_opens_in_google_maps, text)
                role = Role.Button
                onClick(label = str(R.string.p_open_in_google_maps)) { open(); true }
            },
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                flat -> Color.Transparent
                onMap -> Color.White.copy(alpha = ON_MAP_FILL)
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (onMap) BorderStroke(1.dp, Color.White.copy(alpha = ON_MAP_EDGE)) else null,
            shadowElevation = if (onMap || flat) 0.dp else 4.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = if (flat) 0.dp else 12.dp, vertical = if (onMap || flat) 6.dp else 10.dp),
            ) {
                Text(
                    text,
                    color = content,
                    fontFamily = if (flat) null else FontFamily.Monospace,
                    fontWeight = if (flat) FontWeight.Normal else FontWeight.SemiBold,
                    // Numbers read left to right in every language: "-122.1" must not become "122.1-".
                    style = if (flat) {
                        OkType.small.copy(fontSize = FLAT_TEXT, textDirection = TextDirection.Ltr)
                    } else {
                        MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr)
                    },
                    maxLines = 1,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(if (flat) 12.dp else 14.dp),
                )
            }
        }
    }
}
