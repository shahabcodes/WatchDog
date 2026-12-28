package com.shahaabapps.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf

/**
 * A child's face in a circle: the photo their parent chose, else their initial
 * on their own colour. [ring] adds the white edge it has on the map and on cards.
 */
@Composable
fun ChildFace(
    name: String,
    childKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    ring: Dp = 0.dp,
) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(childKey)
    val picture = LocalChildPhotos.current[childKey]
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(if (ring > 0.dp) Modifier.softShadow(6.dp, CircleShape).border(ring, Color.White, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(color.to(dark), color.ink(dark)))),
    ) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size - ring * 2).clip(CircleShape),
            )
        } else {
            Text(
                name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                color = Color.White,
                fontWeight = OkWeight.Title,
                fontSize = (size.value * INITIAL_SIZE).sp,
            )
        }
    }
}

private const val INITIAL_SIZE = 0.42f
