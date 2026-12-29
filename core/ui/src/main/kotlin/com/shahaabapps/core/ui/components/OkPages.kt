package com.shahaabapps.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.icons.BackArrow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The blue sky behind the first screens: sign-in, pairing, "connected". The same in
 * light and dark. The design's three blues, deepest at the top; white words belong in
 * the top half only (on the lightest blue at the bottom they fall under 3:1).
 */
val OkSky: Brush = object : ShaderBrush() {
    // The design's `linear-gradient(168deg, …)`: nearly straight down, leaning a little to the end side.
    override fun createShader(size: Size): Shader {
        val turn = Math.toRadians(SKY_ANGLE)
        val across = sin(turn).toFloat()
        val down = -cos(turn).toFloat()
        val half = (abs(size.width * across) + abs(size.height * down)) / 2f
        val middle = Offset(size.width / 2f, size.height / 2f)
        return LinearGradientShader(
            from = Offset(middle.x - across * half, middle.y - down * half),
            to = Offset(middle.x + across * half, middle.y + down * half),
            colors = SKY_BLUES,
        )
    }
}

private val SKY_BLUES = listOf(Color(0xFF2C6BF5), Color(0xFF4FA6FF), Color(0xFF7CC6FF))
private const val SKY_ANGLE = 168.0

/** Second text on the sky: for the top of the sky, 15 sp or more. */
val OkSkySecond = Color(0xFFE6EEFF)

/**
 * A page under the blue sky: a round back button, the page's name and one line
 * about it in white, then a card rising from the bottom that holds the work.
 */
@Composable
fun OkSkyPage(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(OkSky)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 22.dp),
        ) {
            if (onBack != null) OkSkyBack(onBack) else Spacer(Modifier.height(8.dp))
            Text(title, style = OkType.headline, color = Color.White, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = OkType.body, color = OkSkySecond)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(Shapes.sheet)
                .background(AppTheme.colors.card)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 24.dp),
            content = content,
        )
    }
}

/** The round back button on the sky: white at about one fifth, with a white arrow. 48 dp. */
@Composable
fun OkSkyBack(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = SKY_BUTTON))
            .clickable(role = Role.Button, onClick = onBack),
    ) {
        Icon(OkIcons.BackArrow, contentDescription = str(R.string.ui_back), tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** A full-width second button under the main one: soft grey-blue, dark words. "Send it again", "Not now". */
@Composable
fun OkSoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    WideButton(text, onClick, modifier, enabled, AppTheme.colors.softButton, MaterialTheme.colorScheme.onSurface, icon)
}

/** A full-width button for something that can't be undone: red, white words. "Delete my account". */
@Composable
fun OkDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    WideButton(text, onClick, modifier, enabled, DANGER, Color.White, icon)
}

@Composable
private fun WideButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    fill: Color,
    ink: Color,
    icon: ImageVector?,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .pressBounce(interaction, enabled)
            .clip(Shapes.secondButton)
            .background(if (enabled) fill else fill.copy(alpha = DISABLED))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        val words = if (enabled) ink else ink.copy(alpha = DISABLED_INK)
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = words, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(text, style = OkType.button.copy(fontSize = 17.sp), color = words, textAlign = TextAlign.Center)
    }
}

/** The design's red button. White on it is 4.4:1, which is enough for a button's bold 17 sp words only. */
private val DANGER = Color(0xFFD93D2E)
private const val SKY_BUTTON = 0.22f
private const val DISABLED = 0.4f
private const val DISABLED_INK = 0.7f

/**
 * The dot at the end of a row in a list where one row is chosen: blue with a
 * pale ring on the chosen row, a small grey dot on the others.
 */
@Composable
fun OkChoiceDot(selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) AppTheme.colors.selected else Color.Transparent)
            .semantics { if (selected) contentDescription = str(R.string.ui_selected) },
    ) {
        Box(
            Modifier
                .size(if (selected) 10.dp else 8.dp)
                .clip(CircleShape)
                .background(if (selected) AppTheme.colors.primary else AppTheme.colors.secondaryLabel.copy(alpha = 0.45f)),
        )
    }
}
