package com.shahaabapps.watchdog.feature.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkRoundButton
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.LocalBottomBarInset

/** The four one-tap answers about an app that is new on the child's phone. */
internal enum class LookAnswer { LIMIT, SCREENSHOTS, OPEN, CLOSED }

/** The time a day "Open, 30 minutes a day" sets. */
internal const val LOOK_LIMIT_MINUTES = 30

/**
 * The rule [answer] saves for a new app, from the page as it opens ([this]). Each is a rule the
 * app's own page can set: a time a day, screenshots, nothing, or closed.
 */
internal fun RuleDraft.answered(answer: LookAnswer): RuleDraft = when (answer) {
    LookAnswer.LIMIT -> copy(access = Access.ALLOWED, limit = LOOK_LIMIT_MINUTES, reopenWatched = false)
    LookAnswer.SCREENSHOTS -> copy(access = Access.WATCHED, limit = null, reopenWatched = false)
    LookAnswer.OPEN -> copy(access = Access.ALLOWED, limit = null, reopenWatched = false)
    LookAnswer.CLOSED -> copy(access = Access.BLOCKED, reopenWatched = false)
}

/** "Discord is open" / "Discord stays closed": the note once the answer is saved. */
internal fun lookSavedNote(appLabel: String, answer: LookAnswer): String =
    str(if (answer == LookAnswer.CLOSED) R.string.pu_x_stays_closed else R.string.pu_x_is_open, appLabel)

/**
 * "Leo installed Discord": a new app waiting for the parent, with four answers that each save at a
 * tap and go back to the list. While one is being saved ([busy]) the others can't be tapped.
 */
@Composable
internal fun NewAppLook(
    page: RulePageState.Ready,
    childName: String,
    busy: Boolean,
    onBack: () -> Unit,
    onAnswer: (LookAnswer) -> Unit,
) {
    val label = page.app.label.ifBlank { page.app.packageName }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.card)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = Spacing.lg + LocalBottomBarInset.current),
    ) {
        OkRoundButton(OkIcons.Back, str(R.string.p_back), onBack, Modifier.align(Alignment.Start))
        RisingPage(page.app.packageName) {
            AppIcon(
                base64 = page.app.icon,
                label = page.app.label,
                size = 104.dp,
                modifier = Modifier.rise().padding(top = 8.dp).clip(RoundedCornerShape(30.dp)),
            )
            Text(
                str(R.string.pu_x_installed_x, childName, label),
                style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 32.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.rise().semantics { heading() },
            )
            val closed = page.newAppsBlocked
            val held = if (closed) R.string.pu_it_stays_closed_until_you_choose else R.string.pu_it_has_screenshots_until_you_choose
            Text(
                str(held),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.rise(),
            )
            Spacer(Modifier.height(10.dp))
            CupertinoPrimaryButton(
                str(R.string.pu_open_x_minutes_a_day, LOOK_LIMIT_MINUTES.toString()),
                onClick = { onAnswer(LookAnswer.LIMIT) },
                enabled = !busy,
                modifier = Modifier.rise(),
            )
            OkSoftButton(
                str(R.string.px_open_with_screenshots),
                onClick = { onAnswer(LookAnswer.SCREENSHOTS) },
                enabled = !busy,
                modifier = Modifier.rise(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().rise()) {
                OkSoftButton(str(R.string.pu_open_fully), { onAnswer(LookAnswer.OPEN) }, Modifier.weight(1f), enabled = !busy)
                OkDangerButton(str(R.string.pu_keep_closed), { onAnswer(LookAnswer.CLOSED) }, Modifier.weight(1f), enabled = !busy)
            }
        }
    }
}
