package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import kotlinx.coroutines.delay

/** The sign-in stopped working: say so, instead of "Syncing…" forever. */
@Composable
internal fun SignedOutBanner(onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    val ink = inkOn(AppTheme.colors.destructive)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(horizontal = Spacing.lg)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppTheme.colors.destructive)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Text(
            "You've been signed out. Sign in again to send your changes.",
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSignIn) {
            Text("Sign in", color = ink, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Tells the parent when changes haven't reached the child's phone yet: right after
 * an offline save, "Saved – will reach Emma's phone when you're back online",
 * then a small "Waiting to sync"; "Syncing…" once back online, then "Synced".
 */
@Composable
internal fun SyncPill(pending: Boolean, online: Boolean, childName: String, modifier: Modifier = Modifier) {
    var justSaved by remember { mutableStateOf(false) }
    var justSynced by remember { mutableStateOf(false) }
    var wasPending by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        if (pending && !wasPending) {
            justSynced = false
            justSaved = true
            wasPending = true
            delay(5_000)
            justSaved = false
        } else if (!pending && wasPending) {
            wasPending = false
            justSaved = false
            justSynced = true
            delay(2_500)
            justSynced = false
        }
    }
    val who = childName.ifBlank { "your child" }
    val text = when {
        pending && justSaved && !online -> "Saved – will reach $who's phone when you're back online"
        pending && online -> "Syncing…"
        pending -> "Waiting to sync"
        justSynced -> "Synced"
        else -> null
    }
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = Spacing.lg)
                .clip(RoundedCornerShape(50))
                .background(if (pending) Color(0xFF00133F) else AppTheme.colors.success)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(
                if (pending) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text ?: "",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
