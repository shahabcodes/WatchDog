package com.shahaabapps.shield.feature.kid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The white card that drops from the top of Okiddo Kids when a parent answers an ask while the
// app is open. It only tells: what is open, and for how long, is decided elsewhere.

/** One piece of news: bold [title] over a grey [line], with the app's tile ([app]) or the child's own picture. */
internal class KidBannerNote(val id: Long, val title: String, val line: String, val app: KidApp?)

/** The news now showing at the top. A new one takes the place of the old. */
internal object KidBanners {
    private val note = MutableStateFlow<KidBannerNote?>(null)
    val now: StateFlow<KidBannerNote?> = note.asStateFlow()
    private var last = 0L

    fun show(title: String, line: String, app: KidApp? = null) {
        note.value = KidBannerNote(++last, title, line, app)
    }

    /** Takes down the news [id], if it is still the one showing. */
    fun clear(id: Long) {
        if (note.value?.id == id) note.value = null
    }
}

private const val DROP_MS = 400
private const val LEAVE_MS = 160
private const val SHOWN_MS = 5_200L
private val DropEasing = CubicBezierEasing(0.2f, 1.1f, 0.4f, 1f)

/** It starts this far above its place (its own height and a little more), tipped back. */
private const val DROP_FROM = 1.1f
private const val DROP_TILT = 50f
private val TOP_EDGE = TransformOrigin(0.5f, 0f)

// White with dark words in both themes, as the phone's own banners are.
private val BANNER_INK = Color(0xFF14213D)
private val BANNER_GREY = Color(0xFF5B6780)
private val BANNER_SHAPE = RoundedCornerShape(24.dp)
private val PICTURE = 40.dp

/** Shows the current news under the status bar: it drops in, stays a few seconds, and a tap sends it away. */
@Composable
internal fun KidBannerHost(childId: String, character: ChildCharacter, modifier: Modifier = Modifier) {
    val latest by KidBanners.now.collectAsState()
    // The card keeps the last words while it fades out.
    var drawn by remember { mutableStateOf<KidBannerNote?>(null) }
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
        if (still) shown.snapTo(1f) else shown.animateTo(1f, tween(DROP_MS, easing = DropEasing))
        delay(SHOWN_MS)
        KidBanners.clear(note.id)
    }
    val note = drawn ?: return
    // Dropping in, it comes down from above; leaving, it only fades.
    val leaving = latest == null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .statusBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 12.dp)
            .fillMaxWidth()
            .graphicsLayer {
                val away = if (leaving) 0f else 1f - shown.value
                translationY = -away * DROP_FROM * size.height
                rotationX = away * DROP_TILT
                transformOrigin = TOP_EDGE
                alpha = if (leaving) shown.value.coerceIn(0f, 1f) else 1f
            }
            .softShadow(14.dp, BANNER_SHAPE)
            .clip(BANNER_SHAPE)
            .background(Color.White)
            .clickable(onClickLabel = str(R.string.k_close)) { KidBanners.clear(note.id) }
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        val app = note.app
        if (app != null) {
            KidAppIcon(app.iconBase64, app.label, size = PICTURE)
        } else {
            Box(Modifier.size(PICTURE)) { KidFace(childId, character) }
        }
        Column(Modifier.weight(1f)) {
            Text(
                note.title,
                color = BANNER_INK,
                fontSize = 15.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(note.line, color = BANNER_GREY, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
