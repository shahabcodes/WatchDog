package com.shahaabapps.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Shapes

/**
 * A field without a name above it: a white box with a thin line, 54 dp tall.
 * With a [leadingIcon] it is the design's search field: the icon in the second-text
 * colour 16 dp from the start, the words after it, and no line round the box.
 */
@Composable
fun CupertinoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val edge = when {
        focused -> BorderStroke(2.dp, AppTheme.colors.primary)
        leadingIcon == null -> BorderStroke(1.5.dp, AppTheme.colors.strongLine)
        else -> BorderStroke(1.5.dp, Color.Transparent)
    }
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        interactionSource = interaction,
        placeholder = { Text(placeholder, color = AppTheme.colors.secondaryLabel) },
        leadingIcon = if (leadingIcon == null) {
            null
        } else {
            { Icon(leadingIcon, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp)) }
        },
        textStyle = MaterialTheme.typography.bodyLarge,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        shape = Shapes.field,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.field)
            .heightIn(min = 54.dp)
            .background(AppTheme.colors.card)
            // The design's field: a white box with a firm thin line, so it shows on a white sheet too.
            .border(edge, Shapes.field),
    )
}
