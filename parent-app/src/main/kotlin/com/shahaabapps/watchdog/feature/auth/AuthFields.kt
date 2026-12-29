package com.shahaabapps.watchdog.feature.auth

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.firebase.auth.PasswordRule
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

// Lighthouse palette (fixed — the auth screens are pre-login and always on-brand).
/** Links, ticks and the main button. */
internal val NAVY = Color(0xFF1D4ED8)
internal val NAVY_BORDER = Color(0x59FFFFFF)
internal val SUBTITLE = Color(0xFFDCE8FF)
internal val TITLE_INK = Color(0xFF0F1B3D)
private val SUN = Color(0xFFFFC53D)

/** The blue sky behind the mark, at the top of every signed-out screen. */
internal val AUTH_SKY = Brush.verticalGradient(listOf(Color(0xFF1E55D8), Color(0xFF5C9BF7)))

/** The mark: a head, a wide smile and a small sun, drawn so it stays sharp at any size. */
@Composable
internal fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.17f
        drawArc(
            color = Color.White,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(stroke / 2, -w * 0.08f),
            size = Size(w - stroke, w - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.42f, w * 0.2f))
        drawCircle(SUN, radius = w * 0.085f, center = Offset(w * 0.72f, w * 0.3f))
    }
}
private val INK = Color(0xFF1A1C1E)
private val FIELD_BG = Color(0xFFF7F9FD)
private val FIELD_BORDER = Color(0xFFD4DDF0)
internal val LABEL = Color(0xFF4A5878)

@Composable
internal fun FieldLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LABEL)
}

@Composable
internal fun LhField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        isError = isError,
        placeholder = { Text(placeholder, color = LABEL.copy(alpha = 0.7f)) },
        trailingIcon = trailing,
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = FIELD_BG,
            unfocusedContainerColor = FIELD_BG,
            errorContainerColor = FIELD_BG,
            focusedIndicatorColor = NAVY,
            unfocusedIndicatorColor = FIELD_BORDER,
            errorIndicatorColor = Color(0xFFC1362B),
            focusedTextColor = INK,
            unfocusedTextColor = INK,
        ),
    )
}

@Composable
internal fun LhPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    LhField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = isError,
        trailing = {
            Icon(
                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = if (visible) str(R.string.p_hide_password) else str(R.string.p_show_password),
                tint = LABEL,
                modifier = Modifier.clickable { visible = !visible },
            )
        },
    )
}

@Composable
internal fun PasswordStrength(pw: String) {
    val score = passwordStrengthScore(pw)
    val palette = listOf(Color(0xFFC1362B), Color(0xFFD9622B), Color(0xFFB7860B), Color(0xFF1E8E5A))
    val labels = listOf(
        R.string.pa_password_too_short, R.string.pa_password_weak, R.string.pa_password_okay,
        R.string.pa_password_good, R.string.pa_password_strong,
    )
    val color = if (score > 0) palette[score - 1] else FIELD_BORDER
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(4) { i ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i < score) color else FIELD_BORDER),
                )
            }
        }
        val problem = PasswordRule.problem(pw)
        Text(
            when {
                pw.isEmpty() -> PasswordRule.HINT
                problem != null -> problem
                else -> str(labels[score])
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                pw.isEmpty() -> LABEL
                problem != null -> Color(0xFFC1362B)
                else -> color
            },
        )
    }
}

@Composable
internal fun AuthButton(text: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled && !loading) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "authButtonScale",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) NAVY else NAVY.copy(alpha = 0.4f))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
