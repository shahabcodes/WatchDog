package com.shahaabapps.shield.enforcement

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.shahaabapps.core.common.datastore.ThemePreferences
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.request.RequestRepository
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.model.RequestStatus
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.ThemeMode
import com.shahaabapps.shield.ui.SystemBarIcons
import com.shahaabapps.shield.ui.isAppDark
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.shahaabapps.core.ui.theme.LighthouseType

/** Full-screen block overlay shown when a ruled app is opened and must be blocked. */
@AndroidEntryPoint
class BlockActivity : ComponentActivity() {

    @Inject lateinit var requestRepository: RequestRepository
    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var themePreferences: ThemePreferences

    /** When the parent last answered "Not now" while this screen was up (0 = not yet). */
    private var notNowAt by mutableStateOf(0L)

    /** The parent said no to an ask sent from this screen. */

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = intent.getStringExtra(EXTRA_APP_LABEL) ?: "This app"
        val pkg = intent.getStringExtra(EXTRA_APP_PACKAGE) ?: ""
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "It's off-limits right now."
        val variant = variantFor(reason)

        setContent {
            val themeName by themePreferences.themeModeName.collectAsState(initial = ThemeMode.SYSTEM.name)
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
            AppTheme(themeMode = themeMode) {
                LighthouseType {
                    val dark = isAppDark
                    val bedtime = variant == BlockVariant.BEDTIME
                    SystemBarIcons(lightBackground = !dark && !bedtime)
                    BlockContent(
                        variant = variant,
                        label = label,
                        reason = reason,
                        dark = dark,
                        notNowAt = notNowAt,
                        onAsk = { send(askRequestFor(variant, pkg, label, reason)) },
                        second = when {
                            pkg.isBlank() || isInstallBlock(reason) -> null
                            isHoursBlock(reason) -> SecondAsk("Ask to remove the set hours", "So you can use it at any time") {
                                send(TimeRequest(kind = RequestKind.LIFT_HOURS, appPackage = pkg, appLabel = label))
                            }
                            variant == BlockVariant.BLOCKED -> SecondAsk("Ask to use it with screenshots", "Your parent would see screenshots while you use it") {
                                send(TimeRequest(kind = RequestKind.SUPERVISED_ACCESS, appPackage = pkg, appLabel = label))
                            }
                            else -> null
                        },
                        onDismiss = ::goHome,
                    )
                }
            }
        }

        // If the parent approves while this screen is up, dismiss it and reopen the
        // app — no need for the child to back out and relaunch.
        val childId = authRepository.currentUserIdOrNull()
        if (childId != null) {
            val shownAt = System.currentTimeMillis()
            lifecycleScope.launch {
                requestRepository.observe(childId, 20).collectLatest { reqs ->
                    fun TimeRequest.forThisScreen() =
                        respondedAtMillis >= shownAt && (appPackage == pkg && pkg.isNotBlank() || kind == RequestKind.EXTEND_BEDTIME)
                    val approved = reqs.any { r ->
                        r.status == RequestStatus.APPROVED && r.forThisScreen() &&
                            // Hours lifted: the rule changes; the app opens once it's allowed.
                            r.kind != RequestKind.LIFT_HOURS
                    }
                    if (approved) openAppAndFinish(pkg)
                    // "Not now": say so here and let the child ask again later.
                    reqs.filter { it.status == RequestStatus.DENIED && it.forThisScreen() }
                        .maxOfOrNull { it.respondedAtMillis }
                        ?.let { if (it > notNowAt) notNowAt = it }
                }
            }
        }
    }

    /** Relaunch the just-approved app (the grant is now active) and close the block. */
    private fun openAppAndFinish(pkg: String) {
        val launch = pkg.takeIf { it.isNotBlank() }?.let { packageManager.getLaunchIntentForPackage(it) }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(launch) }
        }
        finishAndRemoveTask()
    }

    private fun send(request: TimeRequest) {
        val childId = authRepository.currentUserIdOrNull() ?: return
        lifecycleScope.launch { runCatching { requestRepository.create(childId, request) } }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finishAndRemoveTask()
    }

    override fun onBackPressed() = goHome()

    companion object {
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_APP_PACKAGE = "extra_app_package"
        const val EXTRA_REASON = "extra_reason"
    }
}

/** A second, optional ask on the block screen (supervised use, or removing set hours). */
private class SecondAsk(val title: String, val subtitle: String, val onClick: () -> Unit)

/** Blocked by the app's allowed/blocked hours (RuleEvaluator's HOURS reasons). */
internal fun isHoursBlock(reason: String): Boolean =
    reason.startsWith("Blocked at this time") || reason.startsWith("Outside allowed hours")

// Shared with the pop-up / split-screen cover (WindowGuard) so both say the same.
internal enum class BlockVariant { TIMESUP, BEDTIME, SCHOOL, BLOCKED }

internal fun variantFor(reason: String): BlockVariant {
    val r = reason.lowercase()
    return when {
        "bedtime" in r -> BlockVariant.BEDTIME
        "school" in r -> BlockVariant.SCHOOL
        "limit" in r || "time" in r || "up" in r -> BlockVariant.TIMESUP
        else -> BlockVariant.BLOCKED
    }
}

internal fun blockTitle(variant: BlockVariant, label: String): String = when (variant) {
    BlockVariant.TIMESUP -> "Time's up for $label"
    BlockVariant.BEDTIME -> "Bedtime. Time to wind down"
    BlockVariant.SCHOOL -> "School time. Stay focused"
    BlockVariant.BLOCKED -> "$label is off for now"
}

/**
 * The line under the title, in plain words for the child. [reason] is the
 * enforcement reason (matched by [variantFor] / [isHoursBlock], so it isn't
 * shown as-is).
 */
internal fun blockMessage(variant: BlockVariant, label: String, reason: String): String = when {
    isInstallBlock(reason) -> "$label didn't come from the Play Store, so it's off for now. You can ask your parent for it below."
    reason.startsWith("This new app") -> "$label is new, so it waits for your parent to say yes. You can ask them below."
    reason.startsWith("Blocked at this time") -> "Your parent turned $label off at this time of day."
    reason.startsWith("Outside allowed hours") -> "Your parent lets you use $label only at set hours."
    variant == BlockVariant.TIMESUP -> "You've used all of today's time for $label. You can ask for a little more below."
    variant == BlockVariant.BEDTIME -> "$label is resting until Bedtime is over."
    variant == BlockVariant.SCHOOL -> "$label is resting until School time is over."
    else -> "Your parent turned $label off. You can ask them for it below."
}

internal fun askLabelFor(variant: BlockVariant): String = when (variant) {
    BlockVariant.TIMESUP -> "Ask for 15 more minutes"
    BlockVariant.BEDTIME -> "Ask to stay up 15 minutes"
    BlockVariant.SCHOOL -> "Ask to use this app"
    BlockVariant.BLOCKED -> "Ask to allow it"
}

/** Why the install guard stops a sideloaded app (EnforcementService's block reason). */
internal const val INSTALL_GUARD_REASON = "This app isn't allowed to be installed from outside the Play Store."

internal fun isInstallBlock(reason: String?): Boolean = reason == INSTALL_GUARD_REASON

/** The request the "Ask…" button sends to the parent for this kind of block. */
internal fun askRequestFor(variant: BlockVariant, pkg: String, label: String, reason: String? = null): TimeRequest = when {
    // Stopped by the install guard: a time grant can't lift it, so ask to allow the app.
    isInstallBlock(reason) -> TimeRequest(kind = RequestKind.ALLOW_INSTALL, appPackage = pkg, appLabel = label)
    else -> timeAsk(variant, pkg, label)
}

private fun timeAsk(variant: BlockVariant, pkg: String, label: String): TimeRequest = when (variant) {
    BlockVariant.TIMESUP -> TimeRequest(kind = RequestKind.MORE_TIME, appPackage = pkg, appLabel = label, minutes = 15)
    BlockVariant.BEDTIME -> TimeRequest(kind = RequestKind.EXTEND_BEDTIME, minutes = 15)
    BlockVariant.SCHOOL -> TimeRequest(kind = RequestKind.USE_IN_SCHOOL, appPackage = pkg, appLabel = label)
    BlockVariant.BLOCKED -> TimeRequest(kind = RequestKind.UNLOCK_APP, appPackage = pkg, appLabel = label)
}

@Composable
private fun BlockContent(
    variant: BlockVariant,
    label: String,
    reason: String,
    dark: Boolean,
    /** When the parent last answered "Not now" (0 = not yet); resets the ask buttons. */
    notNowAt: Long,
    onAsk: () -> Unit,
    /** Blocked apps: ask to use it supervised; hours blocks: ask to remove the hours. */
    second: SecondAsk?,
    onDismiss: () -> Unit,
) {
    val navy = Color(0xFF00133F)
    val gold = Color(0xFFF5B83D)
    val bedtime = variant == BlockVariant.BEDTIME
    // Bedtime is always night-blue; the others follow Shield's light/dark setting.
    val night = bedtime || dark
    val bg = when {
        bedtime -> navy
        dark -> Color(0xFF080B14)
        else -> Color(0xFFF4F6FB)
    }
    val fg = if (night) Color.White else navy
    val sub = if (night) Color(0xFFC7D3F0) else Color(0xFF4A5878)
    val halo = if (night) Color(0xFF0A2E80) else Color(0xFFDCE6FF)
    val iconTint = if (night) gold else Color(0xFF012169)
    val secondBg = if (dark && !bedtime) Color(0xFF1E2C52) else Color(0xFFDCE6FF)
    val secondFg = if (dark && !bedtime) Color.White else navy
    val icon: ImageVector = when (variant) {
        BlockVariant.TIMESUP -> Icons.Filled.Schedule
        BlockVariant.BEDTIME -> Icons.Filled.Bedtime
        BlockVariant.SCHOOL -> Icons.Filled.School
        BlockVariant.BLOCKED -> Icons.Filled.Block
    }
    val title = blockTitle(variant, label)
    val askLabel = askLabelFor(variant)
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(notNowAt) { if (notNowAt > 0L) asked = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(128.dp).clip(CircleShape).background(halo),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(60.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, color = fg, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 30.sp)
            Spacer(Modifier.height(10.dp))
            Text(blockMessage(variant, label, reason), color = sub, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
            if (notNowAt > 0L && !asked) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Your parent said not now. You can ask again later.",
                    color = fg,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (asked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (night) Color(0xFF0A2E80) else Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Sent to your parent. Waiting…",
                    color = fg,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (night) gold else Color(0xFF012169))
                    .clickable { asked = true; onAsk() },
                contentAlignment = Alignment.Center,
            ) {
                Text(askLabel, color = if (night) navy else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            if (second != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(secondBg)
                        .clickable { asked = true; second.onClick() },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(second.title, color = secondFg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(second.subtitle, color = if (dark && !bedtime) Color(0xFFC7D3F0) else Color(0xFF4A5878), fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.5.dp, if (night) Color(0xFF3A5AA8) else Color(0xFFD4DDF0), RoundedCornerShape(18.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text("Go to home screen", color = fg, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
    }
}
