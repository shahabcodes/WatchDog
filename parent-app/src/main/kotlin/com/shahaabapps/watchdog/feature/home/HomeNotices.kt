package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.feature.overview.ProtectionGap

/** The first ask waiting for an answer, with No and Allow, and how many more wait behind it. */
@Composable
internal fun AskCard(
    ask: TimeRequest,
    childName: String,
    more: Int,
    onAnswer: (allow: Boolean) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().padding(top = if (more > 0) 12.dp else 0.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.listCard)
                .background(AppTheme.colors.notice)
                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(askTitle(ask), style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
                Text(askDetail(ask, childName), style = OkType.small, color = AppTheme.colors.secondaryLabel)
            }
            OkSmallButton("No", onClick = { onAnswer(false) })
            OkSmallButton("Allow", onClick = { onAnswer(true) }, filled = true)
        }
        if (more > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-14).dp, y = (-24).dp)
                    // 48 dp to touch around a smaller pill.
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(role = Role.Button, onClick = onMore),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                ) {
                    Text("$more more", fontSize = 14.sp, style = OkType.small, color = MaterialTheme.colorScheme.surface)
                    Icon(OkIcons.Next, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** A protection that is off on a child's phone, and the way to its fix. */
@Composable
internal fun GapCard(gap: ProtectionGap, childName: String, onFix: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.blockedBackground)
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Icon(OkIcons.Alert, contentDescription = null, tint = AppTheme.colors.blocked, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(gapTitle(gap), style = OkType.label, color = MaterialTheme.colorScheme.onSurface)
            Text("$childName's phone", style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
        OkSmallButton("How to fix", onClick = onFix)
    }
}
