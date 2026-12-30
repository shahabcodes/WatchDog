package com.shahaabapps.shield.ui

import android.content.Context
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Remembers that this phone finished setup once, so later launches don't say "Setting up". */
object ShieldLaunches {
    private const val PREFS = "shield_launches"
    private const val KEY_SET_UP = "set_up"

    fun wasSetUp(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SET_UP, false)

    fun markSetUp(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SET_UP, true).apply()
    }
}

@Composable
fun LoadingScreen(modifier: Modifier = Modifier, firstRun: Boolean = true) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppLoader(size = 46.dp)
        Text(
            text = if (firstRun) str(R.string.k_setting_up_okiddo_kids) else str(R.string.k_loading),
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = Spacing.md),
        )
    }
}

@Composable
fun ErrorScreen(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The prototype's full-page state (as "Welcome back"): picture in a square, title, words, one button.
    Column(
        modifier = modifier
            .fillMaxSize()
            .pageWash(AppTheme.colors.groupedBackground, AppTheme.colors.wash)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(AppTheme.colors.selected),
        ) {
            Icon(OkIcons.Cloud, contentDescription = null, tint = AppTheme.colors.primary, modifier = Modifier.size(42.dp))
        }
        Text(
            text = str(R.string.k_cant_connect),
            style = StartType.title,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = message,
            style = OkType.body,
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
        )
        PageButton(str(R.string.k_try_again), PageButtonKind.Primary, onClick = onRetry)
    }
}

/** The prototype's type for the starting-out pages, where the shared styles differ from it. */
internal object StartType {
    /** A page's title: 28 px, weight 750, line 1.1. */
    val title: TextStyle = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp, letterSpacing = TITLE_TRACKING.em)

    /** A button's words: 17 px bold, line 1.15. */
    val button: TextStyle = OkType.button.copy(fontSize = 17.sp, lineHeight = 20.sp, letterSpacing = BUTTON_TRACKING.em)
}

/** The prototype's kinds of full-width button (`.btn.pri`, `.soft`, `.txt`, `.wh`, `.gh`). */
enum class PageButtonKind { Primary, Soft, Plain, White, Ghost }

/**
 * The prototype's button: 54 dp tall (46 for plain words), corners 18, words 17 sp bold.
 * With no [onClick] it is a bar that only says something ("Waiting for a parent").
 */
@Composable
fun PageButton(
    text: String,
    kind: PageButtonKind,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val dark = AppTheme.colors.dark
    val fill = when (kind) {
        PageButtonKind.Primary -> AppTheme.colors.primary.copy(alpha = if (enabled) 1f else DISABLED_ALPHA)
        PageButtonKind.Soft -> if (dark) AppTheme.colors.soft else SOFT_LIGHT
        PageButtonKind.Plain -> Color.Transparent
        PageButtonKind.White -> Color.White
        PageButtonKind.Ghost -> Color.White.copy(alpha = GHOST_ALPHA)
    }
    val ink = when (kind) {
        PageButtonKind.Primary -> AppTheme.colors.onPrimary
        PageButtonKind.Soft -> MaterialTheme.colorScheme.onSurface
        PageButtonKind.Plain -> AppTheme.colors.secondaryLabel
        PageButtonKind.White -> SKY_INK
        PageButtonKind.Ghost -> Color.White
    }
    val press = remember { MutableInteractionSource() }
    val tap = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(press, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            // Plain words are 46 px in the prototype; 48 keeps the touch size.
            .heightIn(min = if (kind == PageButtonKind.Plain) 48.dp else 54.dp)
            .pressBounce(press, enabled)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            .then(tap)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(text, style = StartType.button, color = ink, textAlign = TextAlign.Center)
    }
}

/**
 * The blue sky behind the pairing page and the questions a parent's request asks:
 * the prototype's `linear-gradient(168deg, #2C6BF5, #4FA6FF, #7CC6FF)`.
 */
val StartSky: Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val angle = Math.toRadians(SKY_DEGREES)
        val dx = sin(angle).toFloat()
        val dy = -cos(angle).toFloat()
        // CSS: the line is as long as the box is across in that direction.
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val centre = Offset(size.width / 2f, size.height / 2f)
        return LinearGradientShader(
            from = Offset(centre.x - dx * half, centre.y - dy * half),
            to = Offset(centre.x + dx * half, centre.y + dy * half),
            colors = SKY_COLOURS,
        )
    }
}

/**
 * A plain page's background: [page] with the pale blue [wash] fading out from the
 * very top over [fade] (230 dp on a page with no bar, 160 under a bar).
 */
fun Modifier.pageWash(page: Color, wash: Color, fade: Dp = PAGE_WASH): Modifier =
    background(page).drawBehind { drawRect(Brush.verticalGradient(listOf(wash, Color.Transparent), endY = fade.toPx())) }

/** How far the wash runs down a page that has no bar. */
val PAGE_WASH = 230.dp

private val SOFT_LIGHT = Color(0xFFE9EFF8)
private val SKY_INK = Color(0xFF14213D)
private val SKY_COLOURS = listOf(Color(0xFF2C6BF5), Color(0xFF4FA6FF), Color(0xFF7CC6FF))
private const val SKY_DEGREES = 168.0
private const val GHOST_ALPHA = 0.16f
private const val DISABLED_ALPHA = 0.4f
private const val TITLE_TRACKING = -0.028
private const val BUTTON_TRACKING = -0.008
