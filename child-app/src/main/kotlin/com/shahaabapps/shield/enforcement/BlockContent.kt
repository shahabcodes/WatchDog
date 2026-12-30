package com.shahaabapps.shield.enforcement

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.SettleEasing
import com.shahaabapps.core.ui.components.popWhen
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.tracked
import com.shahaabapps.shield.R

/** The body once the ask is sent; what the parent can answer is the second line of the sent note. */
private fun waitingMessage(): String = str(R.string.kv_waiting_for_an_answer)

/** After "Not now", under "Not right now". The ask buttons are away for an hour, so it says "later". */
private fun notNowMessage(): String = str(R.string.kc3_you_can_ask_again_later)

/** A second, optional ask on the block screen (supervised use, or removing set hours). */
internal class SecondAsk(val title: String, val subtitle: String, val onClick: () -> Unit)

// The closed screen's own colours: light paper whatever the app's appearance, night-blue only at bedtime.
private val INK = Color(0xFF14213D)
private val SECOND_INK = Color(0xFF5B6780)
private val NOTE_SECOND_INK = Color(0xFF46526B)
private val NIGHT_SECOND_INK = Color(0xFFC3D6FF)
private val MAIN_BLUE = Color(0xFF2468EE)
private val LINK_BLUE = Color(0xFF1B5BE0)
private val PALE_BLUE = Color(0xFFE3EEFF)
private val SOFT_BUTTON = Color(0xFFE9EFF8)
private val NOT_NOW_PAPER = Color(0xFFFFE9E3)
private val WAITING_DOT = Color(0xFFF9A01F)
private val HEART = Color(0xFFE8513B)
private val YES_PAPER = Color(0xFFDBF6EC)
private val YES_TICK = Color(0xFF12966B)
private val NIGHT_BADGE = Color(0xFF322F66)
private val NIGHT_BADGE_INK = Color(0xFFB9ACFF)
private val QUIET_BADGE = Color(0xFFECE8FF)
private val QUIET_BADGE_INK = Color(0xFF6A54E8)

private val NIGHT_PAPER = listOf(Color(0xFF101B38), Color(0xFF1C2C5C), Color(0xFF2C4488))
private val BLUE_PAPER = listOf(Color(0xFFDCEBFF), Color(0xFFF1F7FF), Color.White)
private val CORAL_PAPER = listOf(Color(0xFFFFE9E3), Color(0xFFFFF6F3), Color.White)
private val MINT_PAPER = listOf(Color(0xFFDDF7EF), Color(0xFFF3FCF9), Color.White)

/**
 * The page's colour only: night at bedtime, mint for a quiet time, coral for a picture or a downloaded file,
 * mint for a new app, blue otherwise.
 */
private fun paperFor(variant: BlockVariant, label: String, reason: String): List<Color> = when {
    variant == BlockVariant.BEDTIME -> NIGHT_PAPER
    variant == BlockVariant.QUIET -> MINT_PAPER
    isPictureBlock(reason) || isInstallBlock(reason) -> CORAL_PAPER
    // A new app: the screen's own words are the new-app words, in whatever language they are shown.
    blockMessage(variant, label, reason) == str(R.string.kv_block_new_app) -> MINT_PAPER
    else -> BLUE_PAPER
}

@Composable
internal fun BlockContent(
    variant: BlockVariant,
    label: String,
    reason: String,
    /** When the parent last answered "Not now" (0 = not yet); ends the waiting started by a tap here. */
    notNowAt: Long,
    onAsk: () -> Unit,
    /** False where there is nothing to ask the parent for: no ask buttons. */
    canAsk: Boolean = true,
    /**
     * A parent said "Not now" within the last hour: the note stands where the ask buttons were.
     * It can only take the buttons away.
     */
    askHeld: Boolean = false,
    /** How long ago the waiting ask was sent, for the sent card: "1 min ago." */
    sentAgo: String = "",
    /** An ask for this screen is already waiting for the parent (sent here or before). */
    waitingAsk: Boolean,
    /** Withdraws the waiting ask; null until it reaches the server. */
    onCancel: (() -> Unit)?,
    /** Blocked apps: ask to use it supervised; hours blocks: ask to remove the hours. */
    second: SecondAsk?,
    onDismiss: () -> Unit,
    /** The child's picture, drawn over the title; null shows the plain icon instead. */
    face: (@Composable () -> Unit)? = null,
    /** Apps the child can open instead ("Still open for you"); the card stays away when empty. */
    stillOpen: List<OpenApp> = emptyList(),
    /** The closed app, for its own picture beside the child's; blank (or not found) shows the plain icon. */
    appPackage: String = "",
    /**
     * A parent's yes, for the moment before the page closes by itself: its words stand where the title and
     * the asks were. Null at every other time. It only changes what is drawn.
     */
    saidYes: SaidYes? = null,
) {
    // Bedtime is always night-blue; every other closed screen is light paper.
    val bedtime = variant == BlockVariant.BEDTIME
    val fg = if (bedtime) Color.White else INK
    val sub = if (bedtime) NIGHT_SECOND_INK else SECOND_INK
    val icon: ImageVector = when (variant) {
        BlockVariant.TIMESUP -> Icons.Filled.Schedule
        BlockVariant.BEDTIME -> Icons.Outlined.Bedtime
        BlockVariant.SCHOOL -> Icons.Outlined.School
        BlockVariant.BLOCKED, BlockVariant.CLOSED_NOW -> Icons.Filled.Block
        BlockVariant.QUIET -> OkIcons.Head
    }
    val badge = when {
        bedtime -> BadgeColors(NIGHT_BADGE, NIGHT_BADGE_INK)
        variant == BlockVariant.QUIET -> BadgeColors(QUIET_BADGE, QUIET_BADGE_INK)
        else -> BadgeColors(PALE_BLUE, MAIN_BLUE)
    }
    // Bedtime, school and a quiet time show their own sign; an app that is closed shows the app.
    val badgePackage = if (bedtime || variant == BlockVariant.SCHOOL || variant == BlockVariant.QUIET) "" else appPackage
    val title = blockTitle(variant, label, reason)
    // Null where the page has no ask at all (a quiet time the child set).
    val askLabel = askLabelFor(variant, reason)
    val canAskHere = canAsk && askLabel != null
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(notNowAt) { if (notNowAt > 0L) tapped = false }
    // Waiting from the tap until the parent answers or the child cancels; an ask
    // already waiting from earlier counts too.
    val asked = tapped || waitingAsk
    // The words under the title: the yes, else that the ask is waiting ("You can ask … below" is stale once it is sent).
    val words = when {
        saidYes != null -> saidYes.line
        asked -> waitingMessage()
        else -> blockMessage(variant, label, reason)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(paperFor(variant, label, reason)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Everything but the way home, from the top down. On a short screen the picture gives way first.
        Column(modifier = Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(modifier = Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                // The picture settles into place, and pops once more when a yes arrives.
                BlockHero(
                    face,
                    icon,
                    badgePackage,
                    badge,
                    Modifier.weight(1f, fill = false).arrive(fromScale = HERO_FROM).popWhen(saidYes),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    saidYes?.title?.ifBlank { null } ?: title,
                    color = fg,
                    fontSize = 30.sp,
                    fontWeight = OkWeight.PageTitle,
                    textAlign = TextAlign.Center,
                    lineHeight = 34.sp,
                    style = LocalTextStyle.current.tracked(TITLE_TRACKING),
                    // The words rise into place, and again when they become the words of a yes.
                    modifier = Modifier.padding(horizontal = 6.dp).arrive(WORDS_DELAY_MS, rise = WORDS_RISE, again = saidYes != null),
                )
                Spacer(Modifier.height(9.dp))
                if (words.isNotBlank()) {
                    Text(
                        words,
                        color = sub,
                        fontSize = 17.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .arrive(WORDS_DELAY_MS + WORDS_STEP_MS, rise = WORDS_RISE, again = saidYes != null),
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
            val notNowShows = askHeld && canAskHere && !asked
            if (notNowShows && saidYes == null) {
                NotNowCard()
                Spacer(Modifier.height(9.dp))
            }
            if (saidYes != null) {
                // The yes stands where the asks were until the page closes: there is nothing left to ask for.
                YesCard()
            } else if (asked) {
                // A status, not a button: a dot and words, with Cancel as the only action.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(PALE_BLUE)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
                    ) {
                        WaitingDot()
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(str(R.string.kv_sent_to_your_parents), color = INK, fontWeight = OkWeight.Title, fontSize = 16.sp)
                            Text(
                                "$sentAgo ${str(R.string.kv_they_can_say_yes_or_not_now)}".trim(),
                                color = NOTE_SECOND_INK,
                                fontSize = 14.5.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                    if (onCancel != null) {
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .clickable(role = Role.Button) {
                                    tapped = false
                                    onCancel()
                                }
                                .padding(horizontal = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(str(R.string.k_cancel), color = INK, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            } else if (canAskHere && !askHeld) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .clickable { tapped = true; onAsk() }
                        // Inside the tap: the button springs up to its size, and where it is tapped never changes.
                        .arrive(BUTTON_DELAY_MS, fromScale = BUTTON_FROM, fade = false)
                        .background(MAIN_BLUE, RoundedCornerShape(21.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        askLabel.orEmpty(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                if (second != null) {
                    Spacer(Modifier.height(9.dp))
                    // Two lines: grows with the font instead of cutting the subtitle in half.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { tapped = true; second.onClick() }
                            .arrive(BUTTON_DELAY_MS + BUTTON_STEP_MS, fromScale = BUTTON_FROM, fade = false)
                            .background(if (bedtime) Color.White.copy(alpha = 0.16f) else SOFT_BUTTON, RoundedCornerShape(18.dp))
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(second.title, color = fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
                            Text(second.subtitle, color = sub, fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            // Only where there is room for it: on a short screen the title and the ask come first.
            if (stillOpen.isNotEmpty() && LocalConfiguration.current.screenHeightDp >= ROOMY_HEIGHT_DP) {
                Spacer(Modifier.height(18.dp))
                StillOpenCard(stillOpen)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                str(R.string.kw_go_to_home_screen),
                color = if (bedtime) Color.White else LINK_BLUE,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
        }
    }
}

/**
 * The child's picture in a white ring, with what is closed as a badge on its lower corner: the app's own picture,
 * or the sign for bedtime and school. It is as big as the room it is given, up to [HERO_SIZE].
 */
@Composable
private fun BlockHero(
    face: (@Composable () -> Unit)?,
    icon: ImageVector,
    badgePackage: String,
    badge: BadgeColors,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.sizeIn(maxWidth = HERO_SIZE, maxHeight = HERO_SIZE).aspectRatio(1f)) {
        val side = maxWidth
        val scale = side / HERO_SIZE
        // With too little room for a picture there is none: the title and the ask matter more.
        if (side >= HERO_MIN_SIZE && face != null) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.White.copy(alpha = 0.75f)).padding(6.dp * scale)) {
                face()
            }
            HeroBadge(
                icon = icon,
                badgePackage = badgePackage,
                colors = badge,
                size = 82.dp * scale,
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 15.dp * scale, y = 7.dp * scale),
            )
        } else if (side >= HERO_MIN_SIZE) {
            HeroBadge(icon, badgePackage, badge, size = side * 0.6f, modifier = Modifier.align(Alignment.Center))
        }
    }
}

/** The sign's own colours where no app picture is drawn: its square and the sign on it. */
private class BadgeColors(val paper: Color, val ink: Color)

/** A rounded square with a white edge: the closed app's picture, or [icon] on its pale square. */
@Composable
private fun HeroBadge(icon: ImageVector, badgePackage: String, colors: BadgeColors, size: Dp, modifier: Modifier = Modifier) {
    val picture = rememberAppPicture(badgePackage)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.33f))
            .background(Color.White)
            .padding(size * 0.06f),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            Image(picture, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.27f)))
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(size * 0.29f))
                    .background(colors.paper),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.fillMaxSize(0.56f),
                )
            }
        }
    }
}

/** The parent answered "Not now": a quiet pink note where the ask buttons were. They come back after an hour. */
@Composable
private fun NotNowCard() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .arrive(fromScale = CARD_FROM)
            .clip(RoundedCornerShape(24.dp))
            .background(NOT_NOW_PAPER)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(PALE_BLUE),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = HEART, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(str(R.string.kv_not_right_now), color = INK, fontWeight = OkWeight.Title, fontSize = 16.sp)
            Text(notNowMessage(), color = NOTE_SECOND_INK, fontSize = 14.5.sp, lineHeight = 19.sp)
        }
    }
}

/**
 * The parent said yes: a green note where the asks were, read out as it arrives. It is up for the moment
 * before the page closes by itself, and has nothing to tap.
 */
@Composable
private fun YesCard() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .arrive(fromScale = CARD_FROM)
            .clip(RoundedCornerShape(24.dp))
            .background(YES_PAPER)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .arrive(TICK_DELAY_MS, fromScale = TICK_FROM)
                .clip(RoundedCornerShape(15.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(OkIcons.Check, contentDescription = null, tint = YES_TICK, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(str(R.string.kq_they_said_yes), color = INK, fontWeight = OkWeight.Title, fontSize = 16.sp, modifier = Modifier.weight(1f))
    }
}

/**
 * How a part of the closed page arrives: from [fromScale] of its size and [rise] lower, landing with a slight
 * overshoot [ARRIVE_MS] after [delayMs], and once more whenever [again] changes. With [fade] it also fades in.
 * It is drawing only: the part takes its room from the first frame, the page's paper behind it is never moved
 * or faded, and nothing that can be tapped sits inside a part that fades. Still where the phone asks for less motion.
 */
@Composable
private fun Modifier.arrive(
    delayMs: Int = 0,
    fromScale: Float = 1f,
    rise: Dp = 0.dp,
    fade: Boolean = true,
    again: Any? = null,
): Modifier {
    if (rememberReducedMotion()) return this
    val shown = remember(again) { Animatable(0f) }
    LaunchedEffect(again) { shown.animateTo(1f, tween(ARRIVE_MS, delayMs, SettleEasing)) }
    return graphicsLayer {
        val t = shown.value
        val scale = fromScale + (1f - fromScale) * t
        scaleX = scale
        scaleY = scale
        translationY = (1f - t) * rise.toPx()
        if (fade) alpha = (t * FADE_RATE).coerceIn(0f, 1f)
    }
}

/** Each part takes this long to arrive, and is fully drawn well before it has landed. */
private const val ARRIVE_MS = 260
private const val FADE_RATE = 2.5f

/** The picture starts a little small; the words start a little low and follow it, the second line after the title. */
private const val HERO_FROM = 0.86f
private val WORDS_RISE = 16.dp
private const val WORDS_DELAY_MS = 40
private const val WORDS_STEP_MS = 30

/** The ask buttons spring up to their size after the words, the second after the first. */
private const val BUTTON_FROM = 0.92f
private const val BUTTON_DELAY_MS = 90
private const val BUTTON_STEP_MS = 40

/** A note (yes, not now) pops in a little small; the tick in the yes note pops after it. */
private const val CARD_FROM = 0.9f
private const val TICK_FROM = 0.4f
private const val TICK_DELAY_MS = 120

/** The amber dot of a waiting ask. It fades in and out slowly, and stays still where the phone asks for less motion. */
@Composable
private fun WaitingDot() {
    val alpha = if (rememberReducedMotion()) {
        1f
    } else {
        rememberInfiniteTransition(label = "waiting").animateFloat(
            initialValue = 1f,
            targetValue = DOT_DIM,
            animationSpec = infiniteRepeatable(tween(DOT_HALF_BLINK_MS), RepeatMode.Reverse),
            label = "waitingDot",
        ).value
    }
    Box(Modifier.padding(horizontal = 9.dp).size(13.dp).alpha(alpha).clip(CircleShape).background(WAITING_DOT))
}

/** The title is drawn a little tighter, as a share of its size. */
private const val TITLE_TRACKING = -0.035f

/** The waiting dot dims to this and back, [DOT_HALF_BLINK_MS] each way. */
private const val DOT_DIM = 0.35f
private const val DOT_HALF_BLINK_MS = 900

/** The picture on a closed screen is this big where there is room for it. */
private val HERO_SIZE = 180.dp

/** Below this the picture is left out. */
private val HERO_MIN_SIZE = 72.dp

/** Screens at least this tall have room for "Still open for you" under the ask buttons. */
private const val ROOMY_HEIGHT_DP = 700
