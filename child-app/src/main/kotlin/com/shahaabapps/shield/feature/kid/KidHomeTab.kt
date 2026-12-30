package com.shahaabapps.shield.feature.kid

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.enforcement.ProtectionStatusViewModel
import com.shahaabapps.shield.enforcement.SetupChecks
import com.shahaabapps.shield.feature.ask.AskSaid
import com.shahaabapps.shield.feature.ask.AskViewModel
import com.shahaabapps.shield.feature.ask.kidAskSummary
import com.shahaabapps.shield.feature.ask.sentAgo
import com.shahaabapps.shield.feature.message.MessageHomeTiles
import com.shahaabapps.shield.ui.isAppDark
import java.time.LocalTime

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val CARD: Color @Composable get() = kidColors.card
private val NAVY: Color @Composable get() = kidColors.ink
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidHome(
    child: ChildAccount,
    state: KidUiState,
    onSeeApps: () -> Unit,
    onRules: () -> Unit,
    onFinishSetup: () -> Unit,
    onPicture: () -> Unit,
) {
    val askVm: AskViewModel = hiltViewModel()
    val pendingAsk by askVm.pending.collectAsStateWithLifecycle()
    // "Sent to your parents", or that it did not go, the moment it is known.
    val askNotes = mapOf(
        AskSaid.SENT to str(R.string.kv_sent_to_your_parents),
        AskSaid.CANCELLED to str(R.string.ky_ask_cancelled),
        AskSaid.FAILED to str(R.string.ky_that_didnt_go_through),
    )
    LaunchedEffect(askVm) { askVm.said.collect { OkToasts.show(askNotes.getValue(it)) } }
    val answeredNo by askVm.recentNo.collectAsStateWithLifecycle()
    val rest = restNow(state.focus, liftedUntilMillis = state.restLiftedUntilMillis)
    val context = LocalContext.current
    val protectionVm: ProtectionStatusViewModel = hiltViewModel()
    val protection by protectionVm.settings.collectAsStateWithLifecycle()
    val uninstallWanted = SetupChecks.uninstallWanted(context, protection.uninstallBlocked)
    var setupSteps by remember { mutableIntStateOf(SetupChecks.pendingSteps(context, uninstallWanted)) }
    LifecycleResumeEffect(uninstallWanted) {
        setupSteps = SetupChecks.pendingSteps(context, uninstallWanted)
        onPauseOrDispose { }
    }
    // The sheet to ask for more time, and the app it opens on (null: the one whose time is up, or every app).
    var choosingTime by remember { mutableStateOf(false) }
    var timeFor by remember { mutableStateOf<KidApp?>(null) }
    // A closed app that was tapped: its sheet says why and offers the asks.
    var closedApp by remember { mutableStateOf<String?>(null) }

    val photo by hiltViewModel<KidPhotoViewModel>().photo.collectAsStateWithLifecycle()
    val now = remember { System.currentTimeMillis() }
    val character = remember(child.profile.character) { KidPicture.character(context, child) }
    val hasTimeLimit = state.apps.any { it.limitMinutes != null } ||
        state.focus.bedtime.enabled || state.focus.school.enabled || state.focus.quietTimes.isNotEmpty() ||
        state.focus.schoolTimes.isNotEmpty()
    val night = rest?.kind == RestKind.BEDTIME

    Column(modifier = Modifier.fillMaxSize().background(CARD).verticalScroll(rememberScrollState())) {
        KidHero(
            kidGreeting(LocalTime.now().hour, child.profile.name),
            KidLook(child.childId, character, photo),
            onChangePicture = onPicture,
            // Night at bedtime, and whenever the app is dark.
            night = isAppDark || night,
        )
        // The sheet rises over the bottom of the picture.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = -SHEET_LIFT).fillMaxWidth().clip(SHEET).background(CARD),
        ) {
            Box(Modifier.padding(top = 9.dp, bottom = 12.dp).size(width = 42.dp, height = 5.dp).clip(CircleShape).background(GRAB))
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = LocalKidMenuInset.current + 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PlayTimeBlock(playTime(state, rest, bedtimeSoon(state.focus)))

                val waiting = pendingAsk
                if (waiting == null) answeredNo?.let { NotNowNote() }
                when {
                    waiting != null -> AskWaiting(
                        title = str(R.string.k_you_asked_x, kidAskSummary(waiting)),
                        line = str(R.string.kz_x_they_can_say, sentAgo(waiting.createdAtMillis)),
                        onCancel = { askVm.cancel(waiting.id) },
                    )
                    // At Bedtime the ask is to stay up a little, as on the closed-app screen.
                    night -> OkButton(
                        str(R.string.kw_ask_to_stay_up_x_minutes, STAY_UP_MINUTES),
                        onClick = { askVm.askStayUp(STAY_UP_MINUTES) },
                    )
                    // School and the child's own quiet time have nothing to ask for here.
                    rest != null && rest.kind != RestKind.CLOSED -> Unit
                    // Ask for more time: only when a time limit actually applies.
                    hasTimeLimit -> OkButton(str(R.string.k_ask_for_more_time), onClick = { timeFor = null; choosingTime = true })
                }

                if (!state.loading && state.apps.isNotEmpty()) {
                    HomeApps(homeApps(state.apps), now, onRules = onRules) { app ->
                        when {
                            homeAppTimeUp(app, now) -> { timeFor = app; choosingTime = true }
                            homeAppClosed(app, now) -> closedApp = app.packageName
                            // An open app opens; its own rules still apply inside it.
                            !openApp(context, app.packageName) -> onSeeApps()
                        }
                    }
                }

                // Message home and I need help (drawn only once the server side is live).
                MessageHomeTiles()

                // No name yet (pairing can skip the profile step): ask once, so the
                // parent sees a name instead of "Child".
                if (child.profile.name.isBlank()) NameCard()

                // Protected, or what is left to turn on (the parent sees the same gaps
                // as "Protection incomplete"). Either way it opens Setup.
                val bad = setupSteps > 0
                SetupStat(
                    bad = bad,
                    title = when {
                        !bad -> str(R.string.k_youre_protected)
                        setupSteps == 1 -> str(R.string.kz_finish_setup_step_left)
                        else -> str(R.string.kz_finish_setup_steps_left, setupSteps)
                    },
                    line = if (bad) str(R.string.kz_ask_a_grown_up) else str(R.string.kz_connected_location_shared),
                    onClick = onFinishSetup,
                )

                // The evenings in a row the child was ready for bed on time, counted on this phone.
                // Not before the rules have loaded: Bedtime "off" then is not an answer yet.
                if (!state.loading) KidEveningsStrip(state.focus.bedtime)
            }
        }
    }
    closedApp?.let { pkg ->
        KidAppSheet(pkg, state.apps, onDismiss = { closedApp = null }, onUnknown = { closedApp = null; onSeeApps() })
    }
    if (choosingTime) {
        AskTimeSheet(
            apps = state.apps,
            first = timeFor,
            onSend = { minutes, app ->
                askVm.askMoreTime(minutes, app?.packageName.orEmpty(), app?.label.orEmpty())
                choosingTime = false
            },
            onDismiss = { choosingTime = false },
        )
    }
}

/** The minutes "Ask to stay up" asks for: the same as the closed-app screen. */
private const val STAY_UP_MINUTES = 15

/** Opens [packageName] as the phone's home screen would. False when it has nothing to open. */
private fun openApp(context: Context, packageName: String): Boolean {
    if (packageName.isBlank()) return false
    val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}

/** A waiting ask: an amber light, what was asked and when, and "Cancel". */
@Composable
private fun AskWaiting(title: String, line: String, onCancel: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clip(TILE).background(kidColors.chip).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        WaitingDot()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NAVY, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(line, color = if (isAppDark) kidColors.heroSub else SENT_LINE, fontSize = 14.5.sp, lineHeight = 19.sp)
        }
        KidMiniButton(str(R.string.k_cancel), onCancel, fill = Color.White)
    }
}

/** The amber dot of a waiting ask. It dims and comes back slowly, and stays still where the phone asks for less motion. */
@Composable
private fun WaitingDot() {
    val alpha = if (rememberReducedMotion()) {
        1f
    } else {
        rememberInfiniteTransition(label = "waiting").animateFloat(
            initialValue = 1f,
            targetValue = DOT_DIM,
            animationSpec = infiniteRepeatable(tween(DOT_HALF_BLINK_MS, easing = EaseInOut), RepeatMode.Reverse),
            label = "waitingDot",
        ).value
    }
    Box(Modifier.padding(horizontal = 9.dp).size(13.dp).alpha(alpha).clip(CircleShape).background(WAITING))
}

/** "You're protected" in green, or what is left of setup in pale red. Opens Setup. */
@Composable
private fun SetupStat(bad: Boolean, title: String, line: String, onClick: () -> Unit) {
    val dark = isAppDark
    val fill = when {
        bad -> if (dark) BAD_DARK else BAD_LIGHT
        else -> if (dark) GOOD_DARK else GOOD_LIGHT
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(TILE)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        KidIconBox(
            if (bad) OkIcons.Alert else OkIcons.Shield,
            if (bad) KidHues.Yellow else KidHues.Green,
            fill = Color.White.copy(alpha = if (dark) ICON_ON_DARK else ICON_ON_LIGHT),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NAVY, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Text(line, color = MUTED, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(OkIcons.Next, contentDescription = null, tint = MUTED, modifier = Modifier.size(18.dp))
    }
}

private val SHEET = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
private val TILE = RoundedCornerShape(24.dp)
private val GRAB = Color(0xFFD5DCE8)
private val WAITING = Color(0xFFF9A01F)
private val SENT_LINE = Color(0xFF46526B)
private val GOOD_LIGHT = Color(0xFFDBF6EC)
private val GOOD_DARK = Color(0xFF17443F)
private val BAD_LIGHT = Color(0xFFFFE9E3)
private val BAD_DARK = Color(0xFF4A2A33)
private const val ICON_ON_LIGHT = 0.7f
private const val ICON_ON_DARK = 0.12f

/** The waiting dot dims to this and back, [DOT_HALF_BLINK_MS] each way. */
private const val DOT_DIM = 0.35f
private const val DOT_HALF_BLINK_MS = 900
