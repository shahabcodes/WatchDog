package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseColors
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R

// Illustrations always sit on the navy chapter header, in light and dark mode, so
// they use the fixed Lighthouse colours plus the status hues of the light theme.
internal val Gold = LighthouseColors.Gold
internal val NavyDeep = LighthouseColors.NavyDeep
internal val Navy = LighthouseColors.Navy
internal val NavyLight = LighthouseColors.NavyLight
private val NavyMid = LighthouseColors.NavyMid
internal val Outline = LighthouseColors.Outline
internal val Subtitle = LighthouseColors.Subtitle
internal val Night = LighthouseColors.Night
internal val Lilac = LighthouseColors.Lilac
internal val Success = Color(0xFF1E8E5A)
internal val SuccessOnNavy = Color(0xFF7FD1A3)
internal val Warn = Color(0xFFD9622B)
internal val Destructive = Color(0xFFC1362B)
internal val StrengthAmber = Color(0xFFB7860B)
internal val LogAmber = Color(0xFFE5A50A)
internal val Grey = Color(0xFF8A919E)
internal val Ink = Color(0xFF1A1C1E)
internal val Muted = Color(0xFF4A5878)
internal val FieldLine = Color(0xFFD4DDF0)
internal val FieldFill = Color(0xFFF7F9FD)

/** Home's per-app usage colours (USAGE_PALETTE). */
internal val UsagePalette = listOf(Navy, Gold, NavyMid, NavyLight, Grey)

/**
 * The 180dp hero drawing for a chapter, on the hero gradient: a piece of the
 * screen the chapter is about, built from the app's own controls ([Art]), or a
 * small scene in Compose shapes. Most run one gentle loop, and hold its final
 * frame when the system has animations turned off. Read out as [contentDescription].
 */
@Composable
internal fun GuideIllustration(
    chapterId: String,
    contentDescription: String,
    childName: String?,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val name = childName?.trim()?.ifBlank { null } ?: "Sara"
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(AppTheme.colors.heroBrush, alpha = 0.6f)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        when (chapterId) {
            "welcome" -> WelcomeArt(reduced)
            "account" -> AccountArt()
            "add_child" -> AddChildArt(reduced)
            "child_phone" -> ChildPhoneArt(reduced)
            "home" -> HomeArt(name)
            "quick_actions" -> QuickActionsArt(reduced)
            "phone_health" -> PhoneHealthArt()
            "screen_capture" -> ScreenCaptureArt(reduced)
            "map_places" -> MapPlacesArt(reduced)
            "today_history" -> TodayHistoryArt(reduced)
            "activity" -> ActivityArt(reduced)
            "app_rules" -> AppRulesArt()
            "requests" -> RequestsArt(reduced, name)
            "focus_modes" -> FocusModesArt()
            "protection" -> ProtectionArt(reduced)
            "app_installs" -> AppInstallsArt(reduced)
            "alerts" -> AlertsArt(reduced, name)
            "manage_children" -> ManageChildrenArt(reduced, name)
            "settings" -> SettingsArt(reduced)
            "security" -> SecurityArt(reduced)
            "diagnostics" -> DiagnosticsArt(reduced)
            "child_view" -> ChildViewArt(reduced, name)
            else -> TroubleshootingArt(reduced)
        }
        // The controls in a picture are for looking at: a tap on one does nothing.
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
    }
}

/**
 * A 0→1 progress that loops forever, or a constant [hold] (the final frame) under
 * reduced motion. Returned as State so callers read it in the draw/layer phase.
 */
@Composable
internal fun loop(
    reduced: Boolean,
    durationMillis: Int,
    hold: Float = 1f,
    reverse: Boolean = false,
    easing: Easing = LinearEasing,
): State<Float> {
    if (reduced) return rememberUpdatedState(hold)
    val transition = rememberInfiniteTransition(label = "guideLoop")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis, easing = easing),
            if (reverse) RepeatMode.Reverse else RepeatMode.Restart,
        ),
        label = "guideLoopProgress",
    )
}

// ---- Shared pieces ------------------------------------------------------------

/** A rounded phone outline (16dp corners, 1.5dp light stroke) with a small speaker slot. */
@Composable
internal fun PhoneOutline(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .size(width, height)
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, Subtitle, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
                .size(16.dp, 3.dp)
                .clip(CircleShape)
                .background(Subtitle.copy(alpha = 0.6f)),
        )
        content()
    }
}

/** How much smaller than life the app's own controls are drawn in a picture. */
internal const val ART_SCALE = 0.7f

/**
 * A piece of a real screen, [width] wide, built from the app's own controls and
 * drawn smaller than life ([scale]): the sizes inside are the real ones. The
 * words keep one size whatever the phone's font size, so a picture always fits
 * its frame; what it shows is read out by the frame's description instead.
 */
@Composable
internal fun Art(
    width: Dp,
    modifier: Modifier = Modifier,
    scale: Float = ART_SCALE,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, fontScale = 1f)) {
        Column(
            modifier = modifier.width(width),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** A card of the app in a picture: the card colour of the theme, 26 dp corners, its parts 12 dp apart. */
@Composable
internal fun ArtCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** The Menu button as it stands at the bottom of every main page (see MenuPill), for a picture. */
@Composable
internal fun MenuPillArt(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.background
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .softShadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onBackground)
            .heightIn(min = 56.dp)
            .padding(start = 21.dp, end = 26.dp),
    ) {
        Icon(OkIcons.Menu, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Text(str(R.string.p_menu), style = OkType.button.copy(fontSize = 17.sp), color = ink)
    }
}
