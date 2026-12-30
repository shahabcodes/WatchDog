package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.model.TimeRequest
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceWord
import com.shahaabapps.watchdog.feature.overview.ProtectionGap
import com.shahaabapps.watchdog.feature.overview.protectionGaps

/** Every ask waiting for an answer in the family, newest first, each with the child who asks. */
internal fun waitingAsks(kids: List<HomeKid>, live: Map<String, HomeLive>): List<Pair<HomeKid, TimeRequest>> =
    kids.flatMap { kid -> live[kid.key]?.asks.orEmpty().map { kid to it } }.sortedByDescending { it.second.createdAtMillis }

/**
 * The first ask waiting for an answer, with No and Allow, and how many more wait behind it.
 * An ask that is looked at before it is answered (an app to install) has one button, [onLook].
 * The words of the notice open the ask's own page ([onOpen]).
 */
@Composable
internal fun AskCard(
    ask: TimeRequest,
    childName: String,
    more: Int,
    onAnswer: (allow: Boolean) -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    onLook: (() -> Unit)? = null,
    onOpen: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth()) {
        val fill = if (AppTheme.colors.dark) AppTheme.colors.notice else ASK_FILL
        Notice(fill, NOTICE_SECOND, icon = null, iconTint = Color.Unspecified, askTitle(ask), askDetail(ask, childName), onOpen = onOpen) {
            if (onLook != null) {
                OkSmallButton(str(R.string.py_look), onClick = onLook, filled = true)
            } else {
                OkSmallButton(str(R.string.p_no), onClick = { onAnswer(false) }, fill = AppTheme.colors.card)
                OkSmallButton(str(R.string.p_allow), onClick = { onAnswer(true) }, filled = true)
            }
        }
        if (more > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // The pill stands 17 dp over the notice's top edge, inside its 48 dp of touch.
                    .offset(x = (-16).dp, y = (-27).dp)
                    // 48 dp to touch around a smaller pill.
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = str(R.string.p_open_the_inbox), onClick = onMore),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface)
                        .padding(start = 11.dp, end = 7.dp),
                ) {
                    Text(
                        str(R.string.pb_x_more, more),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeightBold,
                        color = MaterialTheme.colorScheme.surface,
                    )
                    Icon(OkIcons.Next, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

/** A protection that is off on one device of a child. */
internal data class DeviceGap(val kidName: String, val phoneId: String, val phoneLabel: String?, val gap: ProtectionGap)

/**
 * The first protection that is off on ANY device of any child, the shown device
 * first. A child with several devices has the device named, so the parent knows
 * which one to pick up.
 */
internal fun firstGap(kids: List<HomeKid>, live: Map<String, HomeLive>): DeviceGap? =
    kids.firstNotNullOfOrNull { kid -> gapsOf(kid, live[kid.key]).firstOrNull() }

/**
 * Every protection that is off on the devices of [kid], the shown device first and
 * the worst first on each: what Home's warning card shows the first of, and the
 * Inbox lists in full. A device that has not reported what it allows has none.
 */
internal fun gapsOf(kid: HomeKid, live: HomeLive?): List<DeviceGap> =
    kid.phones.sortedByDescending { it.id == kid.phoneId }.flatMap { phone ->
        val perms = kid.permissions[phone.id] ?: return@flatMap emptyList()
        // Until the parent's own setting has loaded, uninstall protection is not called missing.
        val wanted = (live?.device(phone.id)?.uninstallWanted ?: live?.uninstallWanted.takeIf { phone.id == kid.phoneId }) == true
        // One of several devices goes by its name; a child's only device by "phone", or "tablet" once it said so.
        val named = if (kid.merged) phone.inWords else deviceWord(phone.kind).takeIf { phone.kind == DeviceKind.TABLET }
        protectionGaps(perms, wanted).map { DeviceGap(kid.name, phone.id, named, it) }
    }

/** Whose device a gap is on: "Leo's phone", "Leo's tablet", or "Leo's Pixel 7a" when Leo has several. */
internal fun gapWhose(gap: DeviceGap): String =
    if (gap.phoneLabel == null) str(R.string.p_x_s_phone, gap.kidName) else str(R.string.pb_x_s_x, gap.kidName, gap.phoneLabel)

/** A protection that is off on a child's device ([whose]: "Leo's phone"), and the way to its fix. */
@Composable
internal fun GapCard(gap: ProtectionGap, whose: String, onFix: () -> Unit, modifier: Modifier = Modifier) {
    Notice(
        if (AppTheme.colors.dark) AppTheme.colors.blockedBackground else WARN_FILL,
        WARN_SECOND,
        // USB debugging has its own mark; every warning is drawn in amber on the pale red card.
        if (gap == ProtectionGap.USB_DEBUGGING) OkIcons.Usb else OkIcons.Alert,
        if (AppTheme.colors.dark) WARN_MARK_DARK else WARN_MARK,
        gapTitle(gap),
        whose,
        modifier,
    ) { OkSmallButton(str(R.string.p_how_to_fix), onClick = onFix, fill = AppTheme.colors.card) }
}

/** Shown while nothing needs an answer and the walk-through has not been taken. */
@Composable
internal fun TipCard(onShow: () -> Unit, modifier: Modifier = Modifier) {
    Notice(
        if (AppTheme.colors.dark) AppTheme.colors.selected else TIP_FILL,
        TIP_SECOND,
        OkIcons.Tour,
        if (AppTheme.colors.dark) WARN_MARK_DARK else WARN_MARK,
        str(R.string.p_new_here),
        str(R.string.p_see_how_it_works_in_one_minute),
        modifier,
    ) { OkSmallButton(str(R.string.p_show_me), onClick = onShow, fill = AppTheme.colors.card) }
}

/** One notice on Home: a title, a line under it, and its buttons at the end. */
@Composable
private fun Notice(
    fill: Color,
    secondLight: Color,
    icon: ImageVector?,
    iconTint: Color,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    /** What a tap on the words opens; null for words that lead nowhere. */
    onOpen: (() -> Unit)? = null,
    buttons: @Composable RowScope.() -> Unit,
) {
    val words = if (onOpen == null) {
        Modifier
    } else {
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = str(R.string.p_other_options), role = Role.Button, onClick = onOpen)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(fill)
            .padding(start = 15.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.padding(end = 5.dp).size(30.dp))
        Column(Modifier.weight(1f).then(words), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 20.sp, fontWeight = OkWeight.Title, letterSpacing = (-0.018).em),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                detail,
                style = OkType.body.copy(fontSize = 15.sp, lineHeight = 19.5.sp),
                color = if (AppTheme.colors.dark) AppTheme.colors.secondaryLabel else secondLight,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        buttons()
    }
}

private val FontWeightBold = androidx.compose.ui.text.font.FontWeight.Bold
private val ASK_FILL = Color(0xFFFFF2CF)
private val WARN_FILL = Color(0xFFFFE9E3)
private val TIP_FILL = Color(0xFFE3EEFF)
private val NOTICE_SECOND = Color(0xFF6B5A2B)
private val WARN_SECOND = Color(0xFF7A4A40)
private val TIP_SECOND = Color(0xFF46526B)
private val WARN_MARK = Color(0xFFC77700)
private val WARN_MARK_DARK = Color(0xFFFFC75A)
