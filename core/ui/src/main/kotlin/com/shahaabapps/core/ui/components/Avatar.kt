package com.shahaabapps.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shahaabapps.core.ui.theme.Brand

/**
 * Pictures chosen for children, by the key an [Avatar] is given as `childId`
 * (the child's id or their kid key). The app provides them at its root, so every
 * avatar of a child shows the picture without each screen passing it along.
 */
val LocalChildPhotos = staticCompositionLocalOf<Map<String, ImageBitmap>> { emptyMap() }

/**
 * Circular avatar showing the photo when available, otherwise a gradient tile
 * with the person's initial. For a child pass [childId]: the colour then follows
 * the child (Brand.avatarColors) and survives a rename; otherwise it's from the name.
 */
@Composable
fun Avatar(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    childId: String? = null,
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (childId != null) Brush.linearGradient(Brand.avatarColors(childId))
                else Brand.avatarGradient(name.hashCode()),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val picture = childId?.let { LocalChildPhotos.current[it] }
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.4f).sp,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
