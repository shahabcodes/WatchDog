package com.shahaabapps.watchdog.feature.overview

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.watchdog.util.backMove
import com.shahaabapps.watchdog.util.forwardMove

/**
 * Rules and the pages inside it (Bedtime, School, Tell me when, downloaded files): a page slides in over
 * Rules and out again, as every deeper screen does. [page] is the page shown, null for Rules itself.
 * With animations removed in the phone's settings they simply change places.
 */
@Composable
internal fun RulesPages(page: String?, modifier: Modifier = Modifier, content: @Composable (String?) -> Unit) {
    val still = rememberReducedMotion()
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            when {
                still -> EnterTransition.None togetherWith ExitTransition.None
                targetState != null -> forwardMove()
                else -> backMove()
            }
        },
        label = "rules page",
        modifier = modifier.fillMaxSize().background(AppTheme.colors.groupedBackground),
    ) { content(it) }
}
