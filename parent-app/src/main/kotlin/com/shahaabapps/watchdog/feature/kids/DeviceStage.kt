package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R

/** The card in a child's own colour that their devices stand on. It holds [StageRow]s. */
@Composable
internal fun DeviceStageCard(childKey: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = AppTheme.colors.dark
    val color = childColorOf(childKey)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(STAGE)
            .background(Brush.linearGradient(listOf(color.from(dark), color.to(dark))))
            .padding(horizontal = 12.dp, vertical = 18.dp),
    ) { content() }
}

/** Two devices side by side, as tall as each other. */
@Composable
internal fun StageRow(content: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.height(IntrinsicSize.Min),
        content = content,
    )
}

/** The child between their devices: their face with a thick edge in the card's own white. */
@Composable
internal fun StageFace(name: String, childKey: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(STAGE_FACE + FACE_EDGE * 2).clip(CircleShape).background(AppTheme.colors.card),
    ) {
        ChildFace(name, childKey, size = STAGE_FACE)
    }
}

/** The line under a device's name: its kind, or [unknown] while its kind is not known or is already its name. */
internal fun deviceUnderline(label: String, kind: DeviceKind?, unknown: String): String =
    kind?.let { deviceKindName(it) }?.takeIf { it != label } ?: unknown

/** One device: its picture, its own name and one line. With [onOpen] it is a button. */
@Composable
internal fun StageTile(
    label: String,
    line: String,
    kind: DeviceKind?,
    modifier: Modifier = Modifier,
    ground: Color = AppTheme.colors.card,
    onOpen: (() -> Unit)? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        modifier = modifier
            .clip(STAGE_TILE)
            .background(ground)
            .then(
                if (onOpen == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button, onClickLabel = str(R.string.p_open_x_2, label), onClick = onOpen)
                },
            )
            .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Icon(
            deviceIcon(kind),
            contentDescription = null,
            tint = AppTheme.colors.accent,
            modifier = Modifier.padding(bottom = 4.dp).size(44.dp),
        )
        Text(label, style = STAGE_NAME, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (line.isNotBlank()) {
            Text(line, style = STAGE_LINE, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
        }
    }
}

/** The place of a device not picked yet: only its edge. */
@Composable
internal fun StageGap(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().heightIn(min = 118.dp).border(2.dp, AppTheme.colors.card, STAGE_TILE))
}

private val STAGE = RoundedCornerShape(28.dp)
private val STAGE_TILE = RoundedCornerShape(22.dp)
private val STAGE_FACE = 66.dp
private val FACE_EDGE = 4.dp
private val STAGE_NAME = OkType.label.copy(fontSize = 15.5.sp, lineHeight = 19.sp, fontWeight = OkWeight.Title)
private val STAGE_LINE = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 18.sp)
