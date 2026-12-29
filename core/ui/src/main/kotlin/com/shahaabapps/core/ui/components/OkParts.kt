package com.shahaabapps.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes

// More of the design's shared parts: a chip, an empty state, a loading block, a version chip.

/**
 * A chip in a row of choices: 48 dp tall, 16 dp corners, 16 dp at the sides, 15 sp
 * bold. White with a firm thin line; the chosen one is filled with the page's ink
 * and written in the page's colour. On a card or in a sheet pass [onCard] true: the
 * design then fills the others with the soft colour and draws no line.
 */
@Composable
fun OkChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onCard: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    val fill = when {
        selected -> ink
        onCard -> AppTheme.colors.soft
        else -> AppTheme.colors.card
    }
    val words = if (selected) AppTheme.colors.groupedBackground else ink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(fill)
            .then(if (selected || onCard) Modifier else Modifier.border(BorderStroke(1.5.dp, AppTheme.colors.strongLine), shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = words, modifier = Modifier.size(20.dp))
        Text(text, style = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp), color = words, maxLines = 1)
    }
}

/**
 * Nothing to show yet: a card with an optional icon, a 19 sp bold line and one
 * quieter line under it, all in the middle.
 */
@Composable
fun OkEmpty(title: String, modifier: Modifier = Modifier, body: String? = null, icon: ImageVector? = null, onCard: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(if (onCard) Color.Transparent else AppTheme.colors.card)
            .padding(horizontal = 20.dp, vertical = 34.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(30.dp))
        Text(
            title,
            style = OkType.label.copy(fontSize = 19.sp, lineHeight = 24.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (body != null) Text(body, style = OkType.body, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
    }
}

/**
 * A grey block standing where something is still loading, with a light band
 * passing over it (still under reduced motion). Size it with [modifier]; the
 * design's blocks are 54 dp tall bars, a 126 dp card ([Shapes.listCard] corners),
 * a 44 dp square, and 14 and 12 dp lines with 5 dp corners.
 */
@Composable
fun OkSkeleton(modifier: Modifier = Modifier, radius: Dp = 16.dp) {
    val soft = AppTheme.colors.soft
    val light = lerp(soft, AppTheme.colors.card, SKELETON_LIGHT)
    val shape = RoundedCornerShape(radius)
    if (rememberReducedMotion()) {
        Box(modifier.clip(shape).background(soft))
        return
    }
    val at by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SKELETON_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "band",
    )
    Box(
        modifier.clip(shape).drawBehind {
            // The light band sits in the middle of a strip three times the block's width, which slides across it.
            val strip = size.width * SKELETON_STRIP
            val from = -(strip - size.width) * (1f - at)
            drawRect(
                Brush.horizontalGradient(
                    SKELETON_BAND_FROM to soft,
                    SKELETON_BAND_MID to light,
                    SKELETON_BAND_TO to soft,
                    startX = from,
                    endX = from + strip,
                ),
                topLeft = Offset.Zero,
                size = size,
            )
        },
    )
}

/** A whole card-sized loading block: 126 dp tall with a card's corners. */
@Composable
fun OkSkeletonCard(modifier: Modifier = Modifier) {
    OkSkeleton(modifier.fillMaxWidth().heightIn(min = 126.dp), radius = 26.dp)
}

/** A bar-sized loading block: 54 dp tall, where a button, a field or a row of chips will be. */
@Composable
fun OkSkeletonBar(modifier: Modifier = Modifier) {
    OkSkeleton(modifier.fillMaxWidth().heightIn(min = 54.dp))
}

/** A version's number on a soft chip: "0.1.409", "New". */
@Composable
fun OkVersionChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

private const val SKELETON_LIGHT = 0.6f
private const val SKELETON_MS = 1500
private const val SKELETON_STRIP = 3f
private const val SKELETON_BAND_FROM = 0.4f
private const val SKELETON_BAND_MID = 0.5f
private const val SKELETON_BAND_TO = 0.6f
