package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// The signed-out screens in the prototype's own values, light and dark.
@Composable
private fun pick(light: Long, dark: Long): Color = Color(if (AppTheme.colors.dark) dark else light)

/** The main button. */
internal val NAVY: Color
    @Composable get() = pick(0xFF2468EE, 0xFF3F7DF4)

/** Links. */
internal val AUTH_LINK: Color
    @Composable get() = pick(0xFF1B5BE0, 0xFF9CC1FF)

/** "Show" and "Hide" at the end of a password field. */
internal val AUTH_SHOW: Color
    @Composable get() = pick(0xFF1B5BE0, 0xFFBDD4FC)
internal val TITLE_INK: Color
    @Composable get() = pick(0xFF14213D, 0xFFF3F7FF)

/** Second text. */
internal val LABEL: Color
    @Composable get() = pick(0xFF5B6780, 0xFFB4C0DA)
internal val AUTH_PAGE: Color
    @Composable get() = pick(0xFFF5F8FD, 0xFF0E1730)

/** Fields, keys and the boxes that are typed or signed in. */
internal val AUTH_CARD: Color
    @Composable get() = pick(0xFFFFFFFF, 0xFF17223F)
internal val AUTH_SOFT: Color
    @Composable get() = pick(0xFFEDF2F9, 0xFF22305A)
internal val AUTH_LINE: Color
    @Composable get() = pick(0xFFE7ECF4, 0xFF27365F)
internal val AUTH_LINE2: Color
    @Composable get() = pick(0xFFCBD5E4, 0xFF4A5E92)

/** "Strong", "Signed": green words on the page. */
internal val AUTH_GOOD_TEXT: Color
    @Composable get() = pick(0xFF137A56, 0xFF7BE3C4)
internal val AUTH_BAD: Color
    @Composable get() = pick(0xFFC4321F, 0xFFFFA99C)

/** The dark ink that stays dark on amber and on the pale tiles, whatever the theme. */
internal val INK_ON_PALE = Color(0xFF14213D)
internal val AUTH_GOOD = Color(0xFF137A56)
internal val AUTH_AMBER = Color(0xFFFFB01F)
private val BAD_EDGE = Color(0xFFE0463A)
private val SUN = Color(0xFFFFC22E)

/** The sky runs 25 degrees off straight down (CSS 155deg). */
private const val SKY_TILT_DEGREES = 25.0
private const val HALF = 2f

/** A gradient along the prototype's 155-degree line, whatever the shape of the box. */
internal fun skyBrush(colors: List<Color>, stops: List<Float>): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val tilt = Math.toRadians(SKY_TILT_DEGREES)
        val dx = sin(tilt).toFloat()
        val dy = cos(tilt).toFloat()
        val reach = (abs(size.width * dx) + abs(size.height * dy)) / HALF
        val centre = Offset(size.width / HALF, size.height / HALF)
        return LinearGradientShader(
            from = Offset(centre.x - dx * reach, centre.y - dy * reach),
            to = Offset(centre.x + dx * reach, centre.y + dy * reach),
            colors = colors,
            colorStops = stops,
        )
    }
}

private const val SKY_MID_STOP = 0.62f

/** The blue sky behind the mark, at the top of every signed-out screen. */
private val AUTH_SKY = skyBrush(listOf(Color(0xFF1F5FE6), Color(0xFF3B82F6), Color(0xFF7CC6FF)), listOf(0f, SKY_MID_STOP, 1f))
private val AUTH_SKY_DARK = skyBrush(listOf(Color(0xFF101B38), Color(0xFF1E2F60), Color(0xFF35529A)), listOf(0f, SKY_MID_STOP, 1f))

/** The sky for the theme: a night blue in the dark one. */
internal fun authSkyBrush(dark: Boolean): Brush = if (dark) AUTH_SKY_DARK else AUTH_SKY

private val BUBBLE = Color(0x21FFFFFF)
private val BUBBLE_BIG = 180.dp
private val BUBBLE_SMALL = 115.dp
private val BUBBLE_BIG_UP = 50.dp
private val BUBBLE_SMALL_UP = 49.dp

/** The sky with its two pale circles rising from the bottom edge. */
internal fun Modifier.authSky(dark: Boolean): Modifier = this
    .clipToBounds()
    .background(authSkyBrush(dark))
    .drawBehind {
        val middle = size.width / HALF
        drawCircle(BUBBLE, radius = BUBBLE_BIG.toPx(), center = Offset(middle, size.height - BUBBLE_BIG_UP.toPx()))
        drawCircle(BUBBLE, radius = BUBBLE_SMALL.toPx(), center = Offset(middle, size.height - BUBBLE_SMALL_UP.toPx()))
    }

/** How wide the closed eyes are drawn, in the mark's own units. */
private const val EYE_STROKE = 0.17f
private const val SUN_EYE_STROKE = 0.14f

/**
 * The mark: a head, a small sun and a wide smile, drawn so it stays sharp at any size.
 * [size] is the width of its box; the drawing itself fills about four fifths of it.
 */
@Composable
internal fun BrandMark(size: Dp, modifier: Modifier = Modifier, eyesClosed: Boolean = false) {
    Canvas(modifier.size(width = size, height = size * (2.6f / 2.7f))) {
        // The prototype's drawing: a box from -1.35,-1.3 that is 2.7 wide and 2.6 tall.
        val u = this.size.width / 2.7f
        val ox = 1.35f * u
        val oy = 1.3f * u
        val smile = Path().apply {
            moveTo(ox - 0.92f * u, oy + 0.02f * u)
            cubicTo(ox - 0.72f * u, oy + 0.98f * u, ox + 0.70f * u, oy + 1.02f * u, ox + 0.94f * u, oy + 0.10f * u)
        }
        drawPath(smile, Color.White, style = Stroke(width = 0.37f * u, cap = StrokeCap.Round))
        if (eyesClosed) {
            // It does not look while a password is typed: two closed lids in place of the head and the sun.
            val lid = Path().apply {
                moveTo(ox - 0.68f * u, oy - 0.40f * u)
                quadraticTo(ox - 0.36f * u, oy - 0.10f * u, ox - 0.04f * u, oy - 0.40f * u)
            }
            val sunLid = Path().apply {
                moveTo(ox + 0.22f * u, oy - 0.18f * u)
                quadraticTo(ox + 0.44f * u, oy + 0.02f * u, ox + 0.66f * u, oy - 0.18f * u)
            }
            drawPath(lid, Color.White, style = Stroke(width = EYE_STROKE * u, cap = StrokeCap.Round))
            drawPath(sunLid, SUN, style = Stroke(width = SUN_EYE_STROKE * u, cap = StrokeCap.Round))
        } else {
            drawCircle(Color.White, radius = 0.36f * u, center = Offset(ox - 0.36f * u, oy - 0.36f * u))
            drawCircle(SUN, radius = 0.235f * u, center = Offset(ox + 0.44f * u, oy - 0.14f * u))
        }
    }
}

/**
 * The mark, small, on the strip of sky that is left while the keyboard is up, clear of the sheet
 * that rides [sheetOverlap] over it: there too it shuts its eyes while a hidden password is typed.
 */
@Composable
internal fun BoxScope.TypingMark(eyesClosed: Boolean, sheetOverlap: Dp) {
    BrandMark(
        size = TYPING_MARK,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = sheetOverlap + TYPING_MARK_GAP),
        eyesClosed = eyesClosed,
    )
}

private val TYPING_MARK = 56.dp
private val TYPING_MARK_GAP = 4.dp

/** The title at the top of a sheet: 29 sp. */
@Composable
internal fun SheetTitle(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        text,
        style = OkType.sheetTitle.copy(fontSize = 29.sp, lineHeight = 32.sp),
        color = TITLE_INK,
        textAlign = textAlign,
        modifier = modifier.semantics { heading() },
    )
}

/** The line under a title, in the second text colour. */
@Composable
internal fun Mut(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(text, fontSize = 16.sp, lineHeight = 22.sp, color = LABEL, textAlign = textAlign, modifier = modifier)
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TITLE_INK)
}

/** What went wrong, under the field it is about. */
@Composable
internal fun FieldError(text: String) {
    Text(text, color = AUTH_BAD, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
}

/** A white box with a thin line, 58 dp tall; the line turns blue while typing and red on a mistake. */
@Composable
internal fun LhField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    onFocus: ((Boolean) -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    if (onFocus != null) LaunchedEffect(focused) { onFocus(focused) }
    val shape = RoundedCornerShape(18.dp)
    val edge = when {
        isError -> BorderStroke(2.5.dp, BAD_EDGE)
        focused -> BorderStroke(2.5.dp, NAVY)
        else -> BorderStroke(1.5.dp, AUTH_LINE2)
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = TITLE_INK),
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        interactionSource = interaction,
        cursorBrush = SolidColor(NAVY),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(AUTH_CARD)
            .border(edge, shape),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 17.dp)) {
                Box(Modifier.weight(1f).padding(end = 4.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = LABEL.copy(alpha = 0.8f), fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

/** The green tick at the end of a field once what is in it is right. It keeps its place while hidden. */
@Composable
internal fun FieldTick(on: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 14.dp)
            .size(30.dp)
            .alpha(if (on) 1f else 0f)
            .clip(CircleShape)
            .background(AUTH_GOOD),
    ) {
        Icon(OkIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

/**
 * A password field with "Show" at its end. With [matches] set it is the second
 * password: the tick shows once both are the same, in place of "Show".
 * [onHiding] hears whether a hidden password is being typed (the mark closes its eyes).
 */
@Composable
internal fun LhPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isError: Boolean = false,
    matches: Boolean? = null,
    onHiding: ((Boolean) -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    if (onHiding != null) LaunchedEffect(focused, visible) { onHiding(focused && !visible) }
    val says = if (visible) str(R.string.p_hide_password) else str(R.string.p_show_password)
    LhField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = isError,
        onFocus = { focused = it },
        trailing = {
            if (matches != null) {
                FieldTick(matches)
            } else {
                Text(
                    if (visible) str(com.shahaabapps.core.ui.R.string.ui_hide) else str(com.shahaabapps.core.ui.R.string.ui_show),
                    color = AUTH_SHOW,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(end = 7.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { visible = !visible }
                        .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
                        .padding(horizontal = 13.dp, vertical = 14.dp)
                        .semantics { contentDescription = says },
                )
            }
        },
    )
}

/** The main button of a signed-out screen: 58 dp for the one that finishes a page, 54 dp for the others. */
@Composable
internal fun AuthButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    tall: Boolean = true,
    soft: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "authButtonScale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (tall) 58.dp else 54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled || loading) 1f else 0.42f)
            .clip(RoundedCornerShape(18.dp))
            .background(if (soft) AUTH_SOFT else NAVY)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = if (soft) NAVY else Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text,
                color = if (soft) TITLE_INK else Color.White,
                fontSize = if (tall) 18.sp else 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A link in the words of a sheet: "Forgot password?", "Create an account". */
@Composable
internal fun AuthLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        color = AUTH_LINK,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
    )
}

/** A centred line that ends in a link: "New here? Create an account". */
@Composable
internal fun AuthLinkLine(lead: String, link: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(lead.trim(), color = LABEL, fontSize = 16.sp)
        Spacer(Modifier.width(5.dp))
        AuthLink(link, onClick)
    }
}

/** A quiet notice with an icon: soft fill, 18 dp corners. */
@Composable
internal fun AuthNote(icon: ImageVector, tint: Color, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AUTH_SOFT)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(3.dp).size(26.dp))
        Text(text, color = TITLE_INK, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
    }
}
