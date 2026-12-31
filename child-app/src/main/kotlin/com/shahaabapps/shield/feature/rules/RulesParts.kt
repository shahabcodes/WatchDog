package com.shahaabapps.shield.feature.rules

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.ChildLockKind
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.shield.feature.kid.KidHue
import com.shahaabapps.shield.feature.kid.KidHues
import com.shahaabapps.shield.feature.kid.KidIconBox
import com.shahaabapps.shield.feature.kid.KidRow
import com.shahaabapps.shield.feature.kid.kidColors

/** The icon of a rule and the colour of its square. */
internal class RuleLook(val icon: ImageVector, val hue: KidHue)

/** How each kind of the child's own rules looks, wherever it is listed. */
internal fun lookOf(kind: ChildLockKind): RuleLook = when (kind) {
    ChildLockKind.APP_LIMIT -> RuleLook(OkIcons.Clock, KidHues.Blue)
    ChildLockKind.APP_BLOCK -> RuleLook(OkIcons.Lock, KidHues.Blue)
    ChildLockKind.APP_HOURS, ChildLockKind.APP_ALLOWED_HOURS -> RuleLook(OkIcons.Rules, KidHues.Blue)
    ChildLockKind.APP_SUPERVISE -> RuleLook(OkIcons.Eye, KidHues.Green)
    ChildLockKind.APP_CHECK_PICTURES -> RuleLook(OkIcons.Picture, KidHues.Coral)
    ChildLockKind.APP_NO_FLOATING -> RuleLook(OkIcons.Float, KidHues.Blue)
    ChildLockKind.APP_NO_HIDDEN -> RuleLook(OkIcons.Mask, KidHues.Violet)
    ChildLockKind.QUIET_TIME -> RuleLook(OkIcons.Head, KidHues.Violet)
    ChildLockKind.INSTALL_BLOCK, ChildLockKind.INSTALL_ALL -> RuleLook(OkIcons.Box, KidHues.Yellow)
    ChildLockKind.PROTECTION -> RuleLook(OkIcons.Shield, KidHues.Green)
}

/** One rule to read: its icon in a coloured square, its name, and what it does. */
internal class RuleRow(val look: RuleLook, val title: String, val text: String)

/** Rules one under the other with thin lines between. They only say what is so: nothing here can be moved. */
@Composable
internal fun RuleRows(rows: List<RuleRow>, modifier: Modifier = Modifier) {
    Column(modifier) {
        rows.forEachIndexed { i, row ->
            KidRow(
                title = row.title,
                sub = row.text,
                leading = { KidIconBox(row.look.icon, row.look.hue) },
                divider = i > 0,
            )
        }
    }
}

/** A quiet sentence under a list or a control. */
@Composable
internal fun RuleHint(text: String, modifier: Modifier = Modifier) {
    Text(text, color = kidColors.muted, fontSize = 15.sp, lineHeight = 21.sp, modifier = modifier)
}

/** [content] once [value] has loaded; until then [placeholder], so nothing is said before it is known. */
@Composable
internal fun <T : Any> Loaded(value: T?, placeholder: @Composable () -> Unit, content: @Composable (T) -> Unit) {
    if (value == null) placeholder() else content(value)
}
