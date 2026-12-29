package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.core.ui.theme.inkOn
import com.shahaabapps.watchdog.R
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
            str(R.string.p_youve_been_signed_out_sign_in),
            color = ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onSignIn) {
            Text(str(R.string.p_sign_in), color = ink, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Tells the parent when changes haven't reached the child's phone yet: right after
 * an offline save, "Saved – will reach Emma's phone when you're back online",
 * then a small "Waiting to sync"; "Syncing…" once back online, then "Synced".
 *
 * A quiet chip in the app's card colour: it was a dark pill the weight of a
 * button, with the "no connection" cloud even while online and sending.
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
            delay(SYNCED_SHOWN_MS)
            justSynced = false
        }
    }
    val who = childName.ifBlank { str(R.string.pc_your_child_lower) }
    val text = when {
        pending && justSaved && !online -> str(R.string.p_saved_will_reach_x_s_phone_when, who)
        pending && online -> str(R.string.p_syncing)
        pending -> str(R.string.p_waiting_to_sync)
        // wasPending covers the one frame before the effect above sets justSynced:
        // without it the chip began to leave, then came back as "Synced".
        justSynced || wasPending -> str(R.string.p_synced)
        else -> null
    }
    // The last words stay while the chip fades out, instead of it emptying first.
    var shown by remember { mutableStateOf("") }
    if (text != null) shown = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(50)
        val moving = !rememberReducedMotion()
        val mark = when {
            pending && online -> SyncMark.Sending
            pending -> SyncMark.Waiting
            else -> SyncMark.Done
        }
        // The outline turns green with the tick, then the chip leaves.
        val outline by animateColorAsState(
            if (mark == SyncMark.Done) AppTheme.colors.success.copy(alpha = 0.55f) else AppTheme.colors.separator,
            tween(MARK_MS),
            label = "syncOutline",
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = Spacing.lg)
                .shadow(6.dp, shape)
                .clip(shape)
                .background(AppTheme.colors.card)
                .syncSweep(AppTheme.colors.accent, on = moving && mark == SyncMark.Sending)
                .border(1.dp, outline, shape)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .animateContentSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Arcs, cloud and tick swap with a short cross-fade, so "Syncing"
            // visibly turns into "Synced".
            AnimatedContent(
                targetState = mark,
                transitionSpec = {
                    (fadeIn(tween(MARK_MS)) + scaleIn(tween(MARK_MS), initialScale = 0.4f)) togetherWith
                        fadeOut(tween(MARK_MS))
                },
                contentAlignment = Alignment.Center,
                label = "syncMark",
            ) { now ->
                when (now) {
                    SyncMark.Sending -> SyncingArcs(AppTheme.colors.accent, moving)
                    SyncMark.Waiting -> Icon(
                        Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.size(16.dp),
                    )
                    SyncMark.Done -> SyncedTick(AppTheme.colors.success, moving)
                }
            }
            Text(
                // The dots are drawn moving beside the word while it is sending.
                if (mark == SyncMark.Sending) shown.removeSuffix("…") else shown,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
            if (mark == SyncMark.Sending) {
                SyncingDots(MaterialTheme.colorScheme.onSurface, moving, Modifier.padding(start = 2.dp))
            }
        }
    }
}

private enum class SyncMark { Sending, Waiting, Done }

private const val SYNCED_SHOWN_MS = 1_500L
private const val MARK_MS = 220
