package com.shahaabapps.watchdog.feature.guide.illustrations

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.HueBlue
import com.shahaabapps.watchdog.feature.focus.HueViolet
import com.shahaabapps.watchdog.feature.focus.HueYellow
import com.shahaabapps.watchdog.feature.focus.ListCard
import com.shahaabapps.watchdog.feature.focus.RowCanvas
import com.shahaabapps.watchdog.feature.focus.RuleDivider
import com.shahaabapps.watchdog.feature.focus.SwitchRuleRow
import com.shahaabapps.watchdog.feature.home.AskCard
import com.shahaabapps.watchdog.feature.home.clock
import com.shahaabapps.watchdog.feature.overview.lockWords
import com.shahaabapps.watchdog.feature.overview.pinWords
import com.shahaabapps.watchdog.feature.usage.Access
import com.shahaabapps.watchdog.feature.usage.LimitChips
import com.shahaabapps.watchdog.feature.usage.OpenCard
import com.shahaabapps.watchdog.feature.usage.RuleDraft
import com.shahaabapps.watchdog.feature.usage.ruleSentence

/** An app's page in small: the Open switch over the sentence of its rule, and the time-a-day chips. */
@Composable
internal fun AppRulesArt() {
    val rule = RuleDraft(access = Access.ALLOWED, watchEvery = 0, limit = SAMPLE_LIMIT, windows = emptyList(), scheduleBlocks = false)
    Art(width = 400.dp) {
        ArtCard {
            OpenCard(access = rule.access, sentence = ruleSentence(SAMPLE_APP, rule), onPick = {}, onHelp = {})
            LimitChips(limit = rule.limit, enabled = true, onPick = {})
        }
    }
}

private const val SAMPLE_APP = "YouTube"
private const val SAMPLE_LIMIT = 60
private const val SAMPLE_ASK_MINUTES = 15

/** Home's card for an ask that waits, with No and Allow; it swells gently, as something waiting does. */
@Composable
internal fun RequestsArt(reduced: Boolean, name: String) {
    val p = loop(reduced, 1400, hold = 0f, reverse = true, easing = FastOutSlowInEasing)
    Art(width = 400.dp) {
        AskCard(
            ask = TimeRequest(kind = RequestKind.MORE_TIME, appLabel = SAMPLE_APP, minutes = SAMPLE_ASK_MINUTES),
            childName = name,
            more = 0,
            onAnswer = {},
            onMore = {},
            modifier = Modifier.graphicsLayer {
                val s = 1f + ASK_SWELL * p.value
                scaleX = s
                scaleY = s
            },
        )
    }
}

private const val ASK_SWELL = 0.03f

/** Bedtime as Rules shows it, over the evening's row of hour bars: standing while the phone is open, flat once it closes. */
@Composable
internal fun FocusModesArt() {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Art(width = 400.dp) {
        ListCard {
            SwitchRuleRow(
                icon = OkIcons.Moon,
                hue = HueViolet,
                title = str(R.string.p_bedtime),
                subtitle = str(R.string.pa_x_to_x, clock(BEDTIME_FROM), clock(BEDTIME_UNTIL)),
                checked = true,
                onChange = {},
            )
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).height(EVENING_ROW_HEIGHT)) {
                RowCanvas(row = EVENING_ROW, start = BEDTIME_FROM, end = BEDTIME_UNTIL, rtl = rtl)
            }
        }
    }
}

/** 9 PM and 7 AM, as minutes of the day. */
private const val BEDTIME_FROM = 21 * 60
private const val BEDTIME_UNTIL = 7 * 60

/** The third of the editor's four rows of bars: 6 PM to midnight. */
private const val EVENING_ROW = 2
private val EVENING_ROW_HEIGHT = 58.dp

/** "Keep the app on their phone" as Rules shows it: two switches, the second one turning on. */
@Composable
internal fun ProtectionArt(reduced: Boolean) {
    val p = loop(reduced, 3200)
    val locked by remember(p) { derivedStateOf { reduced || p.value > LOCK_TURNS_ON_AT } }
    Art(width = 400.dp) {
        ListCard {
            SwitchRuleRow(
                icon = OkIcons.Key,
                hue = HueYellow,
                title = str(R.string.px_needs_a_pin_to_remove),
                subtitle = pinWords(true),
                checked = true,
                onChange = {},
            )
            RuleDivider()
            SwitchRuleRow(
                icon = OkIcons.Lock,
                hue = HueBlue,
                title = str(R.string.px_lock_the_phone_settings),
                subtitle = lockWords(locked),
                checked = locked,
                onChange = {},
            )
        }
    }
}

/** The share of the loop after which the second switch is on. */
private const val LOCK_TURNS_ON_AT = 0.35f

/** An install arrow dropping into a phone, beside a slashed red APK tile. */
@Composable
internal fun AppInstallsArt(reduced: Boolean) {
    val p = loop(reduced, 1800, easing = FastOutSlowInEasing)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Box(Modifier.size(84.dp, 156.dp)) {
            PhoneOutline(70.dp, 110.dp, Modifier.align(Alignment.BottomCenter))
            Icon(
                Icons.Filled.GetApp,
                contentDescription = null,
                tint = Gold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = p.value * 60.dp.toPx()
                        alpha = 0.4f + 0.6f * p.value
                    }
                    .size(40.dp),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(66.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.5.dp, Destructive, RoundedCornerShape(16.dp)),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Android, contentDescription = null, tint = NavyLight, modifier = Modifier.size(26.dp))
                Text("APK", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Canvas(Modifier.fillMaxSize()) {
                val m = 9.dp.toPx()
                drawLine(Destructive, Offset(m, m), Offset(size.width - m, size.height - m), 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}
