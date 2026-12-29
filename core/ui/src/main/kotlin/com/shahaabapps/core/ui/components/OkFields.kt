package com.shahaabapps.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes

/**
 * A field with its name above it: a white box with a thin line, the same in a
 * page and in a sheet. A password field hides what is typed and has "Show".
 */
@Composable
fun OkField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    isError: Boolean = false,
    keyboardType: KeyboardType = if (password) KeyboardType.Password else KeyboardType.Text,
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // The design's field: a firm thin grey line, and a 2 dp blue one while it is typed in.
    val edge = when {
        isError -> BorderStroke(1.5.dp, AppTheme.colors.destructive)
        focused -> BorderStroke(2.dp, AppTheme.colors.primary)
        else -> BorderStroke(1.5.dp, AppTheme.colors.strongLine)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            label,
            style = OkType.small.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        TextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            interactionSource = interaction,
            textStyle = OkType.body.copy(fontSize = 17.sp),
            placeholder = if (placeholder.isEmpty()) {
                null
            } else {
                { Text(placeholder, style = OkType.body.copy(fontSize = 17.sp), color = AppTheme.colors.secondaryLabel) }
            },
            visualTransformation = if (password && !shown) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            trailingIcon = if (!password) {
                null
            } else {
                {
                    Text(
                        if (shown) str(R.string.ui_hide) else str(R.string.ui_show),
                        style = OkType.small,
                        color = AppTheme.colors.accent,
                        modifier = Modifier
                            .clip(Shapes.field)
                            .clickable(role = Role.Button) { shown = !shown }
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .padding(horizontal = 10.dp, vertical = 14.dp),
                    )
                }
            },
            shape = Shapes.field,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = AppTheme.colors.card,
                unfocusedContainerColor = AppTheme.colors.card,
                errorContainerColor = AppTheme.colors.card,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                errorIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .border(edge, Shapes.field)
                .semantics { contentDescription = label },
        )
    }
}
