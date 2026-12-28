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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.ChildFace
import com.shahaabapps.core.ui.components.pressBounce
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.feature.overview.formatDuration

/** What one child's card says. */
internal data class ChildCardText(
    val key: String,
    val name: String,
    /** "At home", "Near Main Street", "Finding…". */
    val place: String,
    /** "1h 45m today"; null while it loads or the phone is offline. */
    val time: String?,
    /** Under the time: "Loading…" before it is known, "Offline" when the phone has gone quiet. */
    val note: String?,
    /** An ask from this child waits for an answer. */
    val asking: Boolean,
)

internal fun childCardText(kid: HomeKid, live: HomeLive?, online: Boolean): ChildCardText {
    val where = Whereabouts(kid.name, known = live?.location != null, place = live?.place, home = live?.home == true, near = live?.near)
    val minutes = live?.minutesToday
    return ChildCardText(
        key = kid.key,
        name = kid.name,
        place = placeLine(where),
        time = minutes?.let { "${formatDuration(it)} today" },
        note = when {
            minutes == null -> "Loading…"
            !online -> "Offline"
            else -> null
        },
        asking = live?.asks?.isNotEmpty() == true,
    )
}

/**
 * The children's cards. One child has a wide card, two have tall ones, three
 * slim ones, and four or more small ones two to a row, the last on its own row
 * when the number is odd. No row is ever left half empty.
 */
@Composable
internal fun ChildCards(cards: List<ChildCardText>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val gap = 12.dp
    when (cardLayout(cards.size)) {
        CardLayout.WIDE -> WideCard(cards[0], onOpen, modifier.fillMaxWidth())
        CardLayout.TALL, CardLayout.SLIM -> {
            val slim = cards.size > 2
            // Equal heights: when one name wraps, the other cards grow with it.
            Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(if (slim) 8.dp else gap)) {
                cards.forEach { TallCard(it, slim, onOpen, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        CardLayout.SMALL -> Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            smallCardRows(cards).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
    val spoken = listOfNotNull(card.name, card.place, card.time, card.note, "Asking for something".takeIf { card.asking })
    return this
        .pressBounce(interaction)
        .softShadow(if (small) 4.dp else 8.dp, shape)
        .clip(shape)
        .background(childColorOf(card.key).brush(AppTheme.colors.dark))
        .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onOpen(card.key) }
        .semantics(mergeDescendants = true) { contentDescription = spoken.joinToString(", ") }
}

@Composable
private fun WideCard(card: ChildCardText, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.childCard(card, small = false, onOpen).padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Face(card, 96.dp)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            CardWords(card, OkType.childName.copy(fontSize = 25.sp, lineHeight = 29.sp), small = false, TextAlign.Start)
        }
    }
}

@Composable
private fun TallCard(card: ChildCardText, slim: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val face = if (slim) 64.dp else 88.dp
    // The face stands half out of the top of the card.
    Box(modifier.padding(top = face / 2)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .childCard(card, small = slim, onOpen)
                .padding(start = 8.dp, end = 8.dp, top = face / 2 + 8.dp, bottom = 14.dp),
        ) {
            CardWords(card, if (slim) OkType.childNameSmall else OkType.childName, small = slim, TextAlign.Center)
        }
        Face(card, face, Modifier.align(Alignment.TopCenter).offset(y = -face / 2))
    }
}

@Composable
private fun SmallCard(card: ChildCardText, wide: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.childCard(card, small = true, onOpen).padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Face(card, 48.dp)
        Spacer(Modifier.width(10.dp))
        if (wide) {
            // Alone on its row: the time moves to the far side.
            Column(Modifier.weight(1f)) { NameAndPlace(card, OkType.childNameSmall, TextAlign.Start) }
            Column(horizontalAlignment = Alignment.End) { TimeLine(card, small = false, TextAlign.End) }
        } else {
            Column(Modifier.weight(1f)) { CardWords(card, OkType.childNameSmall, small = true, TextAlign.Start) }
        }
    }
}

@Composable
private fun CardWords(card: ChildCardText, nameStyle: androidx.compose.ui.text.TextStyle, small: Boolean, align: TextAlign) {
    NameAndPlace(card, nameStyle, align)
    TimeLine(card, small, align)
}

@Composable
private fun NameAndPlace(card: ChildCardText, nameStyle: androidx.compose.ui.text.TextStyle, align: TextAlign) {
    // A name is never cut: it wraps, and a long one is set a little smaller.
    val scale = if (card.name.length > LONG_NAME) LONG_NAME_SCALE else 1f
    Text(
        card.name,
        style = nameStyle.copy(fontSize = nameStyle.fontSize * scale, lineHeight = nameStyle.lineHeight * scale),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = align,
    )
    // The place may be shortened; the child's own page gives it in full.
    Text(
        card.place,
        style = OkType.small,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = PLACE_ALPHA),
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TimeLine(card: ChildCardText, small: Boolean, align: TextAlign) {
    val ink = childColorOf(card.key).ink(AppTheme.colors.dark)
    if (card.time != null) {
        Text(card.time, style = if (small) OkType.cardNumberSmall else OkType.cardNumber, color = ink, textAlign = align)
    }
    if (card.note != null) {
        Text(card.note, style = OkType.small, color = MaterialTheme.colorScheme.onSurface.copy(alpha = PLACE_ALPHA), textAlign = align)
    }
}

/** The child's face, with a small "?" when they are asking for something. */
@Composable
private fun Face(card: ChildCardText, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier) {
        ChildFace(card.name, card.key, size = size, ring = if (size > 60.dp) 4.dp else 3.dp)
        if (card.asking) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(ASK_BADGE),
            ) {
                Text("?", fontSize = 13.sp, fontWeight = OkWeight.Title, color = ASK_INK)
            }
        }
    }
}

private val ASK_BADGE = Color(0xFFFFC53D)
private val ASK_INK = Color(0xFF3B2A00)
private const val LONG_NAME = 9
private const val LONG_NAME_SCALE = 0.86f
private const val PLACE_ALPHA = 0.78f
