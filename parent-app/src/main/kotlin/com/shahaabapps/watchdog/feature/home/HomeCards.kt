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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R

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
)

internal fun childCardText(kid: HomeKid, live: HomeLive?): ChildCardText {
    val where = Whereabouts(kid.name, known = live?.location != null, place = live?.place, home = live?.home == true, near = live?.near)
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
    )
}

/**
 * The children's cards. One child has a wide card, two have tall ones, three
 * slim ones, and four or more small ones two to a row, the last on its own row
 * when the number is odd. No row is ever left half empty.
 */
@Composable
internal fun ChildCards(cards: List<ChildCardText>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    when (cardLayout(cards.size)) {
        CardLayout.WIDE -> WideCard(cards[0], onOpen, modifier.fillMaxWidth())
        CardLayout.TALL, CardLayout.SLIM -> {
            val slim = cards.size > 2
            // Equal heights: when one name wraps, the other cards grow with it.
            Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(if (slim) 8.dp else 9.dp)) {
                cards.forEach { TallCard(it, slim, onOpen, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        CardLayout.SMALL -> Column(modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            smallCardRows(cards).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { SmallCard(it, wide = row.size == 1, onOpen, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
}

/** The card's coloured body: tappable as one button that reads the whole card out. */
@Composable
private fun Modifier.childCard(card: ChildCardText, small: Boolean, onOpen: (String) -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val shape = if (small) Shapes.childCardSmall else Shapes.childCard
    val color = childColorOf(card.key)
    val dark = AppTheme.colors.dark
    val from = color.from(dark)
    val times = if (card.deviceTimes.isEmpty()) {
        card.third
    } else {
        str(R.string.pa_x_left, card.deviceTimes.reduce { all, next -> str(R.string.pa_x_and_x, all, next) })
    }
    val spoken = listOf(card.name, card.second, times, if (card.asking) str(
        R.string.p_asking_for_something,
    ) else "").filter { it.isNotBlank() }
    return this
        .pressBounce(interaction)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(from, lerp(from, color.to(dark), GRADIENT_END))))
        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onOpen(card.key) }
        .clearAndSetSemantics { contentDescription = spoken.joinToString(", ") }
}

/** One child: their figure on the left, standing on the bottom edge, and large words beside it. */
@Composable
private fun WideCard(card: ChildCardText, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val photo = LocalChildPhotos.current[card.key] != null
    Box(modifier.padding(top = FIGURE_ABOVE)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CARD_HEIGHT)
                .childCard(card, small = false, onOpen)
                .padding(start = WIDE_TEXT_FROM, end = 12.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Column {
                Name(card, OkType.childName.copy(fontSize = 30.sp, lineHeight = 34.sp), TextAlign.Start)
                val second = OkType.body.copy(fontSize = 16.5.sp, fontWeight = OkWeight.Mid)
                Second(card, second, TextAlign.Start, Modifier.padding(top = 3.dp, bottom = 5.dp))
                Times(card, OkType.cardNumber.copy(fontSize = 23.sp, lineHeight = 27.sp), TextAlign.Start)
            }
        }
        if (photo) {
            ChildFigure(card.key, WIDE_FIGURE, Modifier.align(Alignment.CenterStart).padding(start = 8.dp).offset(y = FIGURE_ABOVE / 2))
        } else {
            val standing = Modifier.align(Alignment.BottomStart).padding(start = 8.dp).clip(Shapes.childCard)
            ChildFigure(card.key, WIDE_FIGURE, standing, fade = false)
        }
    }
}

/** Two or three children: the figure stands out of the top of the card and fades into the words. */
@Composable
private fun TallCard(card: ChildCardText, slim: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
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
                .childCard(card, small = false, onOpen),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = figure - above - TEXT_OVER_FIGURE, bottom = 12.dp),
            ) {
                Name(card, if (slim) OkType.childName.copy(fontSize = 18.5.sp, lineHeight = 21.sp) else OkType.childName, TextAlign.Center)
                Second(card, OkType.small.copy(fontSize = if (slim) 14.sp else 15.sp, fontWeight = OkWeight.Mid), TextAlign.Center)
                if (slim) Third(card, OkType.cardNumberSmall.copy(fontSize = 16.sp), TextAlign.Center)
                else Times(card, OkType.cardNumber, TextAlign.Center)
            }
        }
        Box(Modifier.align(Alignment.TopCenter)) {
            ChildFigure(card.key, figure)
            if (card.asking && slim) AskMark(Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = 14.dp))
        }
    }
}

/** Four or more children: a face, then the words beside it. Alone on its row, the time moves to the far side. */
@Composable
private fun SmallCard(card: ChildCardText, wide: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.heightIn(min = 68.dp).childCard(card, small = true, onOpen).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box {
            ChildFace(card.name, card.key, size = 50.dp)
            if (card.asking) AskMark(Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Name(card, OkType.childNameSmall, TextAlign.Start)
            Second(card, OkType.small.copy(fontWeight = OkWeight.Mid), TextAlign.Start)
            if (!wide) Third(card, OkType.cardNumberSmall, TextAlign.Start)
        }
        if (wide) Third(card, OkType.cardNumber, TextAlign.End)
    }
}

@Composable
private fun Name(card: ChildCardText, style: TextStyle, align: TextAlign) {
    // A name is never cut: it wraps, and a long one is set a little smaller.
    val scale = if (card.name.length > LONG_NAME) LONG_NAME_SCALE else 1f
    Text(
        card.name,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
        color = CARD_INK.takeUnless { AppTheme.colors.dark } ?: Color.White,
        textAlign = align,
    )
}

@Composable
private fun Second(card: ChildCardText, style: TextStyle, align: TextAlign, modifier: Modifier = Modifier) {
    // The place may be shortened; the child's own page gives it in full.
    Text(
        card.second,
        style = style,
        color = if (AppTheme.colors.dark) Color.White.copy(alpha = SECOND_ALPHA) else CARD_SECOND,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun Third(card: ChildCardText, style: TextStyle, align: TextAlign) {
    if (card.third.isBlank()) return
    Text(card.third, style = style, color = childColorOf(card.key).ink(AppTheme.colors.dark), textAlign = align, maxLines = 1)
}

/**
 * The card's number on a card with room: with two devices the time left on each,
 * a small device mark before it; otherwise the one line.
 */
@Composable
private fun Times(card: ChildCardText, style: TextStyle, align: TextAlign) {
    if (card.deviceTimes.isEmpty()) return Third(card, style, align)
    val ink = childColorOf(card.key).ink(AppTheme.colors.dark)
    val small = style.copy(fontSize = style.fontSize * DEVICE_TIME_SCALE)
    Row(
        horizontalArrangement = Arrangement.spacedBy(
            8.dp,
            if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        card.deviceTimes.forEach { time ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(OkIcons.Phone, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
                Text(time, style = small, color = ink, maxLines = 1, modifier = Modifier.padding(start = 2.dp))
            }
        }
    }
}

/** The small "?" on a child who is asking for something. */
@Composable
private fun AskMark(modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(22.dp).clip(CircleShape).background(ASK_BADGE)) {
        Text("?", fontSize = 13.sp, lineHeight = 14.sp, fontWeight = OkWeight.Title, color = ASK_INK)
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
private val CARD_INK = Color(0xFF14213D)
private val CARD_SECOND = Color(0xFF33415F)
private val ASK_BADGE = Color(0xFFFFC53D)
private val ASK_INK = Color(0xFF3B2A00)
private const val GRADIENT_END = 0.72f
private const val DEVICE_TIME_SCALE = 0.84f
private const val SECOND_ALPHA = 0.82f
private const val LONG_NAME = 9
private const val LONG_NAME_SCALE = 0.86f
private const val SLIM_FROM = 3
