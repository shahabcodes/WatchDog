package com.shahaabapps.watchdog.feature.focus

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.shell.HideMenu

/*
 * The rows, sheets' choices and inner pages of Rules, drawn as the design has
 * them: an icon on its own pale square, a bold name and a quieter line under it.
 */

/** An icon's colours: its pale square and its ink, in light and in dark. */
internal class IconHue(private val fill: Color, private val ink: Color, private val darkFill: Color, private val darkInk: Color) {
    @Composable
    fun fill(): Color = if (AppTheme.colors.dark) darkFill else fill

    @Composable
    fun ink(): Color = if (AppTheme.colors.dark) darkInk else ink
}

internal val HueBlue = IconHue(Color(0xFFE3EEFF), Color(0xFF2468EE), Color(0xFF1D3566), Color(0xFF86B4FF))
internal val HueCoral = IconHue(Color(0xFFFFE9E3), Color(0xFFE8513B), Color(0xFF4A2A33), Color(0xFFFF9A8A))
internal val HueViolet = IconHue(Color(0xFFECE8FF), Color(0xFF6A54E8), Color(0xFF322F66), Color(0xFFB9ACFF))
internal val HueGreen = IconHue(Color(0xFFDBF6EC), Color(0xFF0C8F72), Color(0xFF17443F), Color(0xFF5FD9B6))
internal val HueYellow = IconHue(Color(0xFFFFF0CC), Color(0xFFC77700), Color(0xFF463A1E), Color(0xFFFFC75A))

/** The ink of an icon whose switch is off. */
private val ICON_OFF = Color(0xFF8A95AB)

/** The ring round the dot of the chosen row. */
private val LED_RING = Color(0xFFDCEBFF)

/** "Show me how" in dark. */
private val PILL_INK_DARK = Color(0xFFC3D8FC)

/** An icon on its pale square: 44 dp, the icon 24. [off] greys the icon, as for a switch that is off. */
@Composable
internal fun HueIcon(icon: ImageVector, hue: IconHue, modifier: Modifier = Modifier, off: Boolean = false, onTint: Boolean = false) {
    // On a tile already in the icon's pale colour, the square is a wash of white instead.
    val wash = Color.White.copy(alpha = if (AppTheme.colors.dark) 0.12f else 0.72f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(if (onTint) wash else hue.fill()),
    ) {
        Icon(icon, contentDescription = null, tint = if (off) ICON_OFF else hue.ink(), modifier = Modifier.size(24.dp))
    }
}

/** A row's bold name and the line under it. */
@Composable
internal fun RowWords(title: String, subtitle: String?, modifier: Modifier = Modifier, subtitleColor: Color = Color.Unspecified) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = modifier) {
        Text(title, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp), color = MaterialTheme.colorScheme.onSurface)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (subtitleColor == Color.Unspecified) AppTheme.colors.secondaryLabel else subtitleColor,
            )
        }
    }
}

/**
 * One row of a list card: icon, words and what stands at its end (a switch, a
 * state, an arrow). What a tap does is the caller's [modifier].
 */
@Composable
internal fun RuleRow(
    icon: ImageVector,
    hue: IconHue,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    iconOff: Boolean = false,
    subtitleColor: Color = Color.Unspecified,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        HueIcon(icon, hue, off = iconOff)
        RowWords(title, subtitle, Modifier.weight(1f), subtitleColor)
        trailing()
    }
}

/** A row that opens something: an arrow at its end. */
@Composable
internal fun OpenRow(
    icon: ImageVector,
    hue: IconHue,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleColor: Color = Color.Unspecified,
) {
    val row = modifier.heightIn(min = 68.dp).clickable(role = Role.Button, onClick = onClick)
    RuleRow(icon, hue, title, subtitle, row, subtitleColor = subtitleColor) { RowArrow() }
}

/** The arrow at the end of a row that opens something. */
@Composable
internal fun RowArrow() {
    Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
}

/** A row that is one switch: a tap anywhere turns it, and TalkBack hears its name and state once. */
@Composable
internal fun SwitchRuleRow(
    icon: ImageVector,
    hue: IconHue,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    RuleRow(
        icon,
        hue,
        title,
        subtitle,
        modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        iconOff = !checked,
    ) {
        CupertinoSwitch(checked = checked, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** A card holding rows edge to edge: 26 dp corners, flat on the page. The rows bring their own padding. */
@Composable
internal fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(AppTheme.colors.card),
        content = content,
    )
}

/** The line between two rows of a list card: it starts under the words, not under the icon. */
@Composable
internal fun RuleDivider() {
    HorizontalDivider(color = AppTheme.colors.separator, modifier = Modifier.padding(start = 74.dp, end = 16.dp))
}

/** A grey box at the foot of a page with something to know: a bare icon in its colour and a line or two. */
@Composable
internal fun GreyNote(icon: ImageVector, hue: IconHue, words: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.soft)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = hue.ink(), modifier = Modifier.padding(3.dp).size(26.dp))
        Text(
            words,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One choice in a sheet where one row is chosen: the chosen row is shaded and its dot is blue. */
@Composable
internal fun PickRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) AppTheme.colors.soft else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        RowWords(title, subtitle, Modifier.weight(1f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 9.dp)
                .size(13.dp)
                .clip(CircleShape)
                .background(if (selected) LED_RING else AppTheme.colors.strongLine),
        ) {
            if (selected) Box(Modifier.size(7.dp).clip(CircleShape).background(AppTheme.colors.primary))
        }
    }
}

/** "Show me how": the soft pill under a control that has a live guide. */
@Composable
internal fun ShowHowPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (AppTheme.colors.dark) PILL_INK_DARK else AppTheme.colors.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(AppTheme.colors.soft)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 17.dp),
    ) {
        Icon(OkIcons.Play, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        Text(str(R.string.p_show_me_how), style = OkType.label.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold), color = ink)
    }
}

/**
 * An inner page of Rules drawn in place of it: the pale header with a back
 * arrow and the page's name, then what the page holds, scrolling. Back is
 * [onBack], so a page with changes can ask first.
 */
@Composable
internal fun RulesSubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // A full page: no Menu button floats over it.
    HideMenu()
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = title, onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            content = content,
        )
    }
}
