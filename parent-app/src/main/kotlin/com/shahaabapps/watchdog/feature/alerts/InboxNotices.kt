package com.shahaabapps.watchdog.feature.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkSmallButton
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.overview.Hue

/**
 * Something on one of the child's devices that needs the parent now ("USB
 * debugging is on", on "Leo's phone"): the notices Home shows the first of,
 * listed in full in the Inbox. [onFix] leads where Home's "How to fix" leads.
 */
class InboxNotice(
    val icon: ImageVector,
    val title: String,
    /** Whose device it is on: "Leo's phone", or "Leo's Pixel 7a" when Leo has several. */
    val whose: String,
    val onFix: () -> Unit,
)

/**
 * The notices on one white card, as the prototype's Inbox lists them under the
 * asks: a mark, what is wrong, whose device, and "How to fix" at the end of each.
 */
@Composable
internal fun NoticeCard(notices: List<InboxNotice>, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    Surface(shape = RoundedCornerShape(26.dp), color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp)) {
            notices.forEachIndexed { i, notice ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Hue.YELLOW.fill(dark)),
                    ) {
                        Icon(notice.icon, contentDescription = null, tint = Hue.YELLOW.ink(dark), modifier = Modifier.size(24.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(
                            notice.title,
                            style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            notice.whose,
                            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                            color = AppTheme.colors.secondaryLabel,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    OkSmallButton(str(R.string.p_how_to_fix), onClick = notice.onFix)
                }
                if (i != notices.lastIndex) {
                    Box(Modifier.padding(start = 56.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator))
                }
            }
        }
    }
}
