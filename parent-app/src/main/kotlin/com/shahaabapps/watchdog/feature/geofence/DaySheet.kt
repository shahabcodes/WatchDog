package com.shahaabapps.watchdog.feature.geofence

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.OkChoiceDot
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.watchdog.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One day in "Which day?": "Today" over "Wednesday", or "Monday" over "21 December". */
internal class DayChoice(val date: LocalDate, val title: String, val detail: String)

/** The days offered at a tap, in words, counted back from [today]. */
internal fun dayChoices(today: LocalDate): List<DayChoice> {
    val weekday = DateTimeFormatter.ofPattern("EEEE", AppText.locale())
    val dayOfMonth = DateTimeFormatter.ofPattern("d MMMM", AppText.locale())
    return quickDays(today).mapIndexed { back, day ->
        when (back) {
            0 -> DayChoice(day, str(R.string.p_today), day.format(weekday))
            1 -> DayChoice(day, str(R.string.p_yesterday), day.format(weekday))
            else -> DayChoice(day, day.format(weekday), day.format(dayOfMonth))
        }
    }
}

/**
 * "Which day?": today, yesterday and the two days before, one to a row, the day shown ticked.
 * [onAnother] opens the calendar for a day further back.
 */
@Composable
internal fun DaySheet(date: LocalDate, onPick: (LocalDate) -> Unit, onAnother: () -> Unit, onDismiss: () -> Unit) {
    val choices = remember { dayChoices(LocalDate.now()) }
    OkSheet(str(R.string.pu_which_day), onDismiss) {
        choices.forEach { choice ->
            val chosen = choice.date == date
            DayRow(
                title = choice.title,
                detail = choice.detail,
                modifier = Modifier
                    .background(if (chosen) AppTheme.colors.soft else Color.Transparent, Shapes.field)
                    .selectable(selected = chosen, role = Role.RadioButton) { onPick(choice.date) },
            ) { OkChoiceDot(chosen) }
        }
        // A day further back than these is picked on the calendar; when one is showing, its date is said here.
        DayRow(
            title = str(R.string.pu_another_day),
            detail = if (choices.none { it.date == date }) dateLabel(date) else "",
            modifier = Modifier.clickable(role = Role.Button, onClick = onAnother),
        ) {
            Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun DayRow(title: String, detail: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(Shapes.field)
            .then(modifier)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = OkType.label.copy(fontSize = 16.5.sp), color = MaterialTheme.colorScheme.onSurface)
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal),
                    color = AppTheme.colors.secondaryLabel,
                )
            }
        }
        trailing()
    }
}
