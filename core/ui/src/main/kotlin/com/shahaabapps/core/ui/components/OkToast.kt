package com.shahaabapps.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One note at the foot of the page: what just happened, and sometimes a way to take it back. */
class OkToastNote(val id: Long, val text: String, val action: String?, val onAction: (() -> Unit)?, val stays: Boolean)

/**
 * The app's own short notes ("Leo got 15 more minutes"), in place of the phone's grey ones.
 * Anything may post one; the page that is open shows it with [OkToastHost]. A new note replaces the old.
 */
object OkToasts {
    private val note = MutableStateFlow<OkToastNote?>(null)
    val now: StateFlow<OkToastNote?> = note.asStateFlow()
    private var last = 0L

    /** Says [text] for a few seconds; with [action] (for example "Undo") it stays longer and can be tapped. */
    fun show(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
        note.value = OkToastNote(++last, text, action, onAction, stays = false)
    }

    /** Says [text] until [clear] is called with what this returns, or another note replaces it: for something still going on. */
    fun hold(text: String): Long {
        note.value = OkToastNote(++last, text, null, null, stays = true)
        return last
    }

    /** Takes down the note [id], if it is still the one showing. */
    fun clear(id: Long) {
        if (note.value?.id == id) note.value = null
    }
}

private const val POP_MS = 260
private const val LEAVE_MS = 160
private const val SHOWN_MS = 3_600L
private const val SHOWN_WITH_ACTION_MS = 10_000L
private val POP_FROM = 20.dp
private val POP_EASING = CubicBezierEasing(0.3f, 1.4f, 0.4f, 1f)
private val TOAST_GROUND = Color(0xFF14213D)
private val TOAST_GROUND_DARK = Color(0xFF2F56B8)
private val TOAST_ACTION = Color(0xFFFFC95E)

/** Shows the current note: a dark bar that rises a little and fades in, then leaves by itself. */
@Composable
fun OkToastHost(modifier: Modifier = Modifier, start: Dp = 18.dp, end: Dp = 18.dp, minHeight: Dp = 56.dp) {
    val latest by OkToasts.now.collectAsState()
    // The bar keeps the last note's words while it fades out.
    var drawn by remember { mutableStateOf<OkToastNote?>(null) }
    val shown = remember { Animatable(0f) }
    val still = rememberReducedMotion()
    LaunchedEffect(latest?.id) {
        val note = latest
        if (note == null) {
            if (!still) shown.animateTo(0f, tween(LEAVE_MS))
            shown.snapTo(0f)
            drawn = null
            return@LaunchedEffect
        }
        drawn = note
        shown.snapTo(0f)
        if (still) shown.snapTo(1f) else shown.animateTo(1f, tween(POP_MS, easing = POP_EASING))
        if (!note.stays) {
            delay(if (note.action != null) SHOWN_WITH_ACTION_MS else SHOWN_MS)
            OkToasts.clear(note.id)
        }
    }
    val note = drawn ?: return
    OkToastBar(
        text = note.text,
        action = note.action,
        onAction = {
            note.onAction?.invoke()
            OkToasts.clear(note.id)
        },
        modifier = modifier
            .padding(start = start, end = end)
            .graphicsLayer {
                translationY = (1f - shown.value) * POP_FROM.toPx()
                alpha = shown.value.coerceIn(0f, 1f)
            },
        minHeight = minHeight,
    )
}

/** The bar of a note by itself: the words, and [action] at its end. For a page that places its own note. */
@Composable
fun OkToastBar(text: String, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            // On a dark page the note is lighter than the page, so it still stands off it.
            .background(if (AppTheme.colors.dark) TOAST_GROUND_DARK else TOAST_GROUND)
            .heightIn(min = minHeight)
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text,
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        if (action != null) {
            Text(
                action,
                color = TOAST_ACTION,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
