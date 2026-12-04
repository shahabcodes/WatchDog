package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.LighthouseColors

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
 * The 180dp hero drawing for a chapter: Compose shapes and Material icons on the
 * hero gradient. Each one runs a single gentle loop, and holds its final frame
 * when the system has animations turned off. Read out as [contentDescription].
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
            "account" -> AccountArt(reduced)
            "add_child" -> AddChildArt(reduced)
            "child_phone" -> ChildPhoneArt(reduced)
            "home" -> HomeArt(reduced, name)
            "quick_actions" -> QuickActionsArt(reduced)
            "phone_health" -> PhoneHealthArt(reduced)
            "screen_capture" -> ScreenCaptureArt(reduced)
            "map_places" -> MapPlacesArt(reduced)
            "today_history" -> TodayHistoryArt(reduced)
            "activity" -> ActivityArt(reduced)
            "app_rules" -> AppRulesArt(reduced)
            "requests" -> RequestsArt(reduced, name)
            "focus_modes" -> FocusModesArt(reduced)
            "protection" -> ProtectionArt(reduced)
            "app_installs" -> AppInstallsArt(reduced)
            "alerts" -> AlertsArt(reduced, name)
            "manage_children" -> ManageChildrenArt(reduced, name)
            "settings" -> SettingsArt(reduced)
            "security" -> SecurityArt(reduced)
            "diagnostics" -> DiagnosticsArt(reduced)
            "child_view" -> ChildViewArt(reduced)
            else -> TroubleshootingArt(reduced)
        }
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

// The shield outline, as shares of its height (Y) and width (X).
private const val SHIELD_SHOULDER_Y = 0.16f
private const val SHIELD_SIDE_END_Y = 0.48f
private const val SHIELD_CURVE_Y = 0.76f
private const val SHIELD_TIP_CURVE_Y = 0.92f
private const val SHIELD_TIP_LEFT_X = 0.26f
private const val SHIELD_TIP_RIGHT_X = 0.74f

internal fun shieldPath(w: Float, h: Float, x: Float = 0f, y: Float = 0f) = Path().apply {
    moveTo(x + w / 2f, y)
    lineTo(x + w, y + h * SHIELD_SHOULDER_Y)
    lineTo(x + w, y + h * SHIELD_SIDE_END_Y)
    cubicTo(x + w, y + h * SHIELD_CURVE_Y, x + w * SHIELD_TIP_RIGHT_X, y + h * SHIELD_TIP_CURVE_Y, x + w / 2f, y + h)
    cubicTo(x + w * SHIELD_TIP_LEFT_X, y + h * SHIELD_TIP_CURVE_Y, x, y + h * SHIELD_CURVE_Y, x, y + h * SHIELD_SIDE_END_Y)
    lineTo(x, y + h * SHIELD_SHOULDER_Y)
    close()
}

/** Shield's mark, as the child app draws it: a navy shield with a gold rim and tick. */
@Composable
internal fun ShieldMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val rim = size.width * 0.08f
        val w = size.width - rim
        val h = size.height - rim
        val path = shieldPath(w, h, rim / 2f, rim / 2f)
        drawPath(path, Navy)
        drawPath(path, Gold, style = Stroke(width = rim))
        val tick = Path().apply {
            moveTo(size.width * 0.3f, size.height * 0.5f)
            lineTo(size.width * 0.45f, size.height * 0.64f)
            lineTo(size.width * 0.71f, size.height * 0.36f)
        }
        drawPath(tick, Gold, style = Stroke(width = size.width * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A white illustration card (22dp corners), the stand-in for a Watch Dog card. */
@Composable
internal fun WhiteCard(width: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}
