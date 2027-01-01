package com.shahaabapps.watchdog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.kids.deviceIcon
import com.shahaabapps.watchdog.util.PresenceLine
import com.shahaabapps.watchdog.util.presenceText

/** What one child's card says. */
internal data class ChildCardText(
    val key: String,
    val name: String,
    /** "At home", "Near Main Street", "Bedtime", "Finding…". */
    val second: String,
    /** "1h 45m left", "until 7 AM", "No limits"; empty until it is known. */
    val third: String,
    /** An ask from this child waits for an answer. */
    val asking: Boolean,
    /** Bedtime is on: the card is drawn a little quieter. */
    val asleep: Boolean,
    /** The time left on each of two devices, for a card with room; else empty and [third] has the least. */
    val deviceTimes: List<String> = emptyList(),
    /** What each device of a child with several is (phone, tablet, null when it has not said); else empty. */
    val deviceKinds: List<DeviceKind?> = emptyList(),
    /** Which of [deviceKinds] [third] is the time of, drawn before it; -1 when it is no one device's. */
    val least: Int = -1,
    /** "Online, last used 12 min ago"; empty until a device has been heard from. */
    val presence: String = "",
    /** The same in fewer words, for a slim or small card. */
    val presenceShort: String = "",
    val online: Boolean = false,
)

/** Every device of theirs is a computer, so there is no place to show. */
internal val HomeKid.noPlace: Boolean get() = phones.isNotEmpty() && phones.all { it.kind == DeviceKind.COMPUTER }

/** What the device [id] said it is, else what its model must be. */
private fun HomeKid.kindOfDevice(id: String): DeviceKind? = permissions[id]?.deviceKind ?: phones.firstOrNull { it.id == id }?.kind

internal fun childCardText(kid: HomeKid, live: HomeLive?, now: Long = System.currentTimeMillis()): ChildCardText {
    val where = Whereabouts(
        kid.name,
        known = live?.location != null,
        place = live?.place,
        home = live?.home == true,
        near = live?.near,
        noPlace = kid.noPlace,
    )
    // With several devices the card's one number is the device with the least left.
    val devices = live?.devices.orEmpty()
    val least = if (devices.size > 1) leastLeft(devices) else null
    val loaded = devices.size <= 1 || devices.all { it.hasLimits != null && (it.hasLimits == false || it.leftMinutes != null) }
    val lines = cardLines(
        where,
        live?.focus,
        leftMinutes = if (devices.size > 1) least?.leftMinutes ?: 0.takeIf { loaded } else live?.leftMinutes,
        hasLimits = if (devices.size > 1) (least != null).takeIf { loaded } else live?.hasLimits,
    )
    return ChildCardText(
        key = kid.key,
        name = kid.name,
        second = lines.second,
        third = lines.third,
        asking = live?.asks?.isNotEmpty() == true,
        asleep = live?.focus?.kind == FocusKind.BEDTIME,
        deviceTimes = if (live?.focus == null) deviceTimes(devices) else emptyList(),
        deviceKinds = if (devices.size > 1) devices.map { kid.kindOfDevice(it.phoneId) } else emptyList(),
        least = if (live?.focus == null && least != null) devices.indexOf(least) else -1,
        presence = kid.presence?.let { presenceText(it, now) }.orEmpty(),
        presenceShort = kid.presence?.let { presenceText(it, now, short = true) }.orEmpty(),
        online = kid.presence?.online(now) == true,
    )
}

/**
 * The children's cards. One child has a wide card, two have tall ones, three
 * slim ones, and four or more small ones two to a row, the last on its own row
 * when the number is odd. No row is ever left half empty. With [drag] each card is
 * somewhere a held quick action can be dropped.
 */
@Composable
internal fun ChildCards(cards: List<ChildCardText>, onOpen: (String) -> Unit, modifier: Modifier = Modifier, drag: ActionDrag? = null) {
    when (cardLayout(cards.size)) {
        CardLayout.WIDE -> WideCard(cards[0], onOpen, modifier.fillMaxWidth(), drag)
        CardLayout.TALL, CardLayout.SLIM -> {
            val slim = cards.size > 2
            // Equal heights: when one name wraps, the other cards grow with it.
            Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(if (slim) 8.dp else 9.dp)) {
                cards.forEach { TallCard(it, slim, onOpen, Modifier.weight(1f).fillMaxHeight(), drag) }
            }
        }
        CardLayout.SMALL -> Column(modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            smallCardRows(cards).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { SmallCard(it, wide = row.size == 1, onOpen, Modifier.weight(1f).fillMaxHeight(), drag) }
                }
            }
        }
    }
}

/** The card's coloured body: tappable as one button that reads the whole card out. */
@Composable
private fun Modifier.childCard(card: ChildCardText, small: Boolean, onOpen: (String) -> Unit, drag: ActionDrag?): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val shape = if (small) Shapes.childCardSmall else Shapes.childCard
    val color = childColorOf(card.key)
    val dark = AppTheme.colors.dark
    val times = if (card.deviceTimes.isEmpty()) {
        card.third
    } else {
        str(R.string.pa_x_left, card.deviceTimes.reduce { all, next -> str(R.string.pa_x_and_x, all, next) })
    }
    val spoken = listOf(card.name, card.second, times, card.presence, if (card.asking) str(
        R.string.p_asking_for_something,
    ) else "").filter { it.isNotBlank() }
    return this
        .dropCard(drag, card.key, shape)
        .pressBounce(interaction)
        .clip(shape)
        .background(Brush.verticalGradient(color.cardFill(dark)))
        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onOpen(card.key) }
        .clearAndSetSemantics { contentDescription = spoken.joinToString(", ") }
}

/** One child: their figure on the left, standing on the bottom edge, and large words beside it. */
@Composable
private fun WideCard(card: ChildCardText, onOpen: (String) -> Unit, modifier: Modifier = Modifier, drag: ActionDrag? = null) {
    val photo = LocalChildPhotos.current[card.key] != null
    Box(modifier.padding(top = FIGURE_ABOVE)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CARD_HEIGHT)
                .childCard(card, small = false, onOpen, drag)
                .padding(start = WIDE_TEXT_FROM, end = 12.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Column {
                Name(card, OkType.childName.copy(fontSize = 30.sp, lineHeight = 34.sp), TextAlign.Start)
                val second = OkType.body.copy(fontSize = 16.5.sp, fontWeight = OkWeight.Mid)
                Second(card, second, TextAlign.Start, Modifier.padding(top = 3.dp, bottom = 5.dp))
                Times(card, OkType.cardNumber.copy(fontSize = 23.sp, lineHeight = 27.sp), TextAlign.Start, WIDE_TIMES)
                Seen(card, short = false, size = 14f, Modifier.padding(top = 5.dp))
            }
        }
        if (photo) {
            val at = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).offset(y = FIGURE_ABOVE / 2)
            ChildFigure(card.key, WIDE_FIGURE, at, dim = card.asleep)
        } else {
            val standing = Modifier.align(Alignment.BottomStart).padding(start = 8.dp).clip(Shapes.childCard)
            ChildFigure(card.key, WIDE_FIGURE, standing, fade = false, dim = card.asleep)
        }
    }
}

/** Two or three children: the figure stands out of the top of the card and fades into the words. */
@Composable
private fun TallCard(
    card: ChildCardText,
    slim: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    drag: ActionDrag? = null,
) {
    val figure = if (slim) SLIM_FIGURE else TALL_FIGURE
    val above = if (slim) SLIM_ABOVE else TALL_ABOVE
    Box(modifier.padding(top = FIGURE_GAP)) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .padding(top = above)
                .fillMaxWidth()
                .fillMaxHeight()
                .heightIn(min = CARD_HEIGHT)
                .childCard(card, small = false, onOpen, drag),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (slim) 4.dp else 6.dp,
                        end = if (slim) 4.dp else 6.dp,
                        top = figure - above - TEXT_OVER_FIGURE,
                        bottom = if (slim) 11.dp else 12.dp,
                    ),
            ) {
                val name = OkType.childName
                val named = if (slim) name.copy(fontSize = 18.5.sp, lineHeight = 21.sp) else name.copy(lineHeight = 23.5.sp)
                Name(card, named, TextAlign.Center)
                val second = OkType.small.copy(fontWeight = OkWeight.Mid)
                val sized = if (slim) second.copy(fontSize = 14.5.sp, lineHeight = 17.sp) else second.copy(lineHeight = 19.5.sp)
                Second(card, sized.copy(fontSize = if (slim) 14.5.sp else 15.sp), TextAlign.Center)
                if (slim) {
                    Third(card, OkType.cardNumberSmall.copy(letterSpacing = (-0.03).em), TextAlign.Center, Modifier.padding(top = 1.dp))
                } else {
                    Times(card, OkType.cardNumber, TextAlign.Center, TALL_TIMES)
                }
                Seen(card, short = true, size = if (slim) 12.5f else 13.5f, Modifier.padding(top = 3.dp))
            }
        }
        Box(Modifier.align(Alignment.TopCenter)) { ChildFigure(card.key, figure, dim = card.asleep) }
        // The mark sits on the card's top corner, a little over its edge.
        if (card.asking && slim) AskMark(small = false, Modifier.align(Alignment.TopEnd).padding(top = above - 9.dp, end = 5.dp))
    }
}

/** Four or more children: a face, then the words beside it. Alone on its row, the time moves to the far side. */
@Composable
private fun SmallCard(
    card: ChildCardText,
    wide: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    drag: ActionDrag? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .heightIn(min = 77.dp)
            .childCard(card, small = true, onOpen, drag)
            .padding(start = 9.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box {
            // The face stands on a pale round ground, not on the child's own colour again.
            val ground = Color.White.copy(alpha = if (AppTheme.colors.dark) FACE_GROUND_DARK else FACE_GROUND)
            ChildFace(card.name, card.key, size = 54.dp, ground = ground)
            if (card.asking) AskMark(small = true, Modifier.align(Alignment.TopStart).offset(x = 31.5.dp, y = (-11).dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Name(card, OkType.childNameSmall.copy(lineHeight = 19.5.sp), TextAlign.Start)
            val second = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 17.5.sp, fontWeight = OkWeight.Mid)
            Second(card, second, TextAlign.Start, lines = 1)
            if (!wide) Third(card, OkType.cardNumberSmall.copy(lineHeight = 18.5.sp), TextAlign.Start)
            Seen(card, short = true, size = 12.5f)
        }
        if (wide) Third(card, OkType.cardNumber.copy(fontSize = 19.sp), TextAlign.End, Modifier.padding(end = 10.dp))
    }
}

@Composable
private fun Name(card: ChildCardText, style: TextStyle, align: TextAlign) {
    // A name is never cut: it wraps, and a long one is set a little smaller.
    val scale = if (card.name.length > LONG_NAME) LONG_NAME_SCALE else 1f
    Text(
        card.name,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale, letterSpacing = (-0.025).em),
        color = CARD_INK.takeUnless { AppTheme.colors.dark } ?: Color.White,
        textAlign = align,
    )
}

@Composable
private fun Second(card: ChildCardText, style: TextStyle, align: TextAlign, modifier: Modifier = Modifier, lines: Int = 2) {
    // The place may be shortened; the child's own page gives it in full.
    Text(
        card.second,
        style = style,
        color = if (AppTheme.colors.dark) CARD_SECOND_DARK else CARD_SECOND,
        textAlign = align,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Whether the child's phone answers and when it was last used, under everything else on the card. */
@Composable
private fun Seen(card: ChildCardText, short: Boolean, size: Float, modifier: Modifier = Modifier) {
    if (card.presence.isBlank()) return
    PresenceLine(
        online = card.online,
        text = if (short) card.presenceShort else card.presence,
        style = OkType.small.copy(fontSize = size.sp, lineHeight = (size * DEVICE_TIME_LINE).sp, fontWeight = OkWeight.Mid),
        color = if (AppTheme.colors.dark) CARD_SECOND_DARK else CARD_SECOND,
        modifier = modifier,
    )
}

@Composable
private fun Third(card: ChildCardText, style: TextStyle, align: TextAlign, modifier: Modifier = Modifier) {
    if (card.third.isBlank()) return
    val tight = if (style.letterSpacing.isUnspecified) style.copy(letterSpacing = (-0.02).em) else style
    val ink = childColorOf(card.key).cardInk(AppTheme.colors.dark)
    if (card.least !in card.deviceKinds.indices) {
        Text(card.third, style = tight, color = ink, textAlign = align, maxLines = 1, modifier = modifier)
        return
    }
    // Several devices and room for one number: the mark says whose it is, the phone's or the tablet's.
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(deviceIcon(card.deviceKinds[card.least]), contentDescription = null, tint = ink, modifier = Modifier.size(LEAST_MARK))
        Text(card.third, style = tight, color = ink, textAlign = align, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
    }
}

/**
 * The card's number on a card with room: with two devices the time left on each,
 * a small device mark before it; otherwise the one line.
 */
@Composable
private fun Times(card: ChildCardText, style: TextStyle, align: TextAlign, look: TimesLook) {
    if (card.deviceTimes.isEmpty()) return Third(card, style, align, Modifier.padding(top = 1.dp))
    val ink = childColorOf(card.key).cardInk(AppTheme.colors.dark)
    val small = style.copy(fontSize = look.text.sp, lineHeight = (look.text * DEVICE_TIME_LINE).sp, letterSpacing = (-0.03).em)
    Row(
        horizontalArrangement = Arrangement.spacedBy(
            look.gap,
            if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
        ),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = look.above),
    ) {
        card.deviceTimes.forEachIndexed { i, time ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val mark = deviceIcon(card.deviceKinds.getOrNull(i))
                Icon(mark, contentDescription = null, tint = ink, modifier = Modifier.size(look.icon))
                Text(time, style = small, color = ink, maxLines = 1, modifier = Modifier.padding(start = 3.dp))
            }
        }
    }
}

/** How the two devices' times are set on a card: the type size, the device mark, and the room around them. */
private class TimesLook(val text: Float, val icon: Dp, val gap: Dp, val above: Dp)

private val TALL_TIMES = TimesLook(text = 16f, icon = 17.dp, gap = 10.dp, above = 3.dp)
private val WIDE_TIMES = TimesLook(text = 16.5f, icon = 18.dp, gap = 9.dp, above = 6.dp)

/** The small "?" on a child who is asking for something, with an edge that lifts it off the card. */
@Composable
private fun AskMark(small: Boolean, modifier: Modifier = Modifier) {
    val edge = if (small) 2.5.dp else 3.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(AppTheme.colors.card)
            .padding(edge)
            .size(if (small) 25.dp else 27.dp)
            .clip(CircleShape)
            .background(ASK_BADGE),
    ) {
        Text("?", fontSize = if (small) 15.sp else 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, color = ASK_INK)
    }
}

/** Room left above a row of cards for the figures that stand out of them. */
internal fun figureRoom(children: Int): Dp = if (children > SLIM_FROM) 0.dp else FIGURE_ROOM

private val CARD_HEIGHT = 164.dp
private val FIGURE_ROOM = 0.dp

/** Between the sheet's handle and the top of a figure standing out of its card. */
private val FIGURE_GAP = 14.dp
private val FIGURE_ABOVE = 4.dp
private val TALL_FIGURE = 150.dp
private val TALL_ABOVE = 28.dp
private val SLIM_FIGURE = 122.dp
private val SLIM_ABOVE = 14.dp
private val WIDE_FIGURE = 168.dp
private val WIDE_TEXT_FROM = 190.dp

/** How far the words rise into the faded foot of the figure. */
private val TEXT_OVER_FIGURE = 34.dp
private val LEAST_MARK = 16.dp
private val CARD_INK = Color(0xFF14213D)
private val CARD_SECOND = Color(0xFF33415F)
private val CARD_SECOND_DARK = Color(0xFFD6E1F6)
private val ASK_BADGE = Color(0xFFFFC23D)
private val ASK_INK = Color(0xFF14213D)
private const val DEVICE_TIME_LINE = 1.25f
private const val FACE_GROUND = 0.62f
private const val FACE_GROUND_DARK = 0.14f
private const val LONG_NAME = 9
private const val LONG_NAME_SCALE = 0.86f
private const val SLIM_FROM = 3
