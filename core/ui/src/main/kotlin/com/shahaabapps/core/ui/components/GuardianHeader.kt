package com.shahaabapps.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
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
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.tracked

/**
 * The header of an inner page: a plain back arrow at the start, the page's name
 * in the middle, and room for one or two actions at the end. The arrow turns
 * round for right-to-left languages.
 */
@Composable
fun GuardianHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val wash = AppTheme.colors.wash
    Box(
        modifier = modifier
            .fillMaxWidth()
            // The pale blue of the design's header: solid behind the header (and the
            // status bar), then fading into the page under it, behind whatever comes next.
            .drawBehind {
                drawRect(wash)
                drawRect(
                    Brush.verticalGradient(listOf(wash, wash.copy(alpha = 0f)), startY = size.height, endY = size.height + FADE.toPx()),
                    topLeft = Offset(0f, size.height),
                    size = Size(size.width, FADE.toPx()),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = Spacing.xs)
            .heightIn(min = 48.dp),
    ) {
        Text(
            title,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 23.sp).tracked(TITLE_TRACKING),
            fontWeight = OkWeight.Title,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                // Clear of the arrow and of the actions, so the name stays in the middle.
                .padding(horizontal = SIDE)
                .semantics { heading() },
        )
        if (onBack != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
            ) {
                Icon(
                    OkIcons.BackArrow,
                    contentDescription = str(R.string.ui_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterEnd), content = trailing)
    }
}

private val SIDE = 56.dp

/** The design draws its titles a little tight. */
private const val TITLE_TRACKING = -0.028f

/** How far under the header its pale blue fades out. */
private val FADE = 160.dp
