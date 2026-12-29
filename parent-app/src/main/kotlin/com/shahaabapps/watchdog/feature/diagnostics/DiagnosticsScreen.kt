package com.shahaabapps.watchdog.feature.diagnostics

import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.firebase.diagnostics.DiagLevel
import com.shahaabapps.core.ui.components.CupertinoSwitch
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.tour.tourTarget
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.guide.FeatureGuides
import com.shahaabapps.watchdog.feature.guide.ShowMeHowButton
import com.shahaabapps.watchdog.ui.shell.Hue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: DiagnosticsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    // The phone's 12/24-hour choice, as everywhere else in the app.
    val clock = remember(context) {
        val locale = Locale.getDefault()
        val skeleton = if (DateFormat.is24HourFormat(context)) "HHmmss" else "hmmssa"
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
    val day = remember { SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd"), Locale.getDefault()) }
    LaunchedEffect(Unit) { viewModel.refresh() }
    val share = {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, viewModel.exportText())
        }
        context.startActivity(Intent.createChooser(send, str(R.string.p_share_diagnostics)))
    }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).navigationBarsPadding()) {
        GuardianHeader(title = str(R.string.px_help_report), onBack = onBack) {
            ShowMeHowButton(FeatureGuides.DIAGNOSTICS)
            // Sharing is how a parent sends a report, so it sits in the header.
            val label = str(R.string.p_share)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = label, onClick = share)
                    .tourTarget("diag.share"),
            ) {
                Icon(
                    Icons.Outlined.IosShare,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CollectRow(state.enabled, viewModel::setEnabled, Modifier.tourTarget("diag.collect"))
            // Whose log: this phone, my account, or a child's phone.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.tourTarget("diag.sources")) {
                items(state.sources) { src -> SourceChip(src.label, src.key == state.selected) { viewModel.select(src.key) } }
            }
            if (state.loading) Text(str(R.string.p_loading), style = LOG_TEXT, color = AppTheme.colors.secondaryLabel)
            state.error?.let { Text(it, style = LOG_TEXT, color = AppTheme.colors.destructive) }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(Shapes.listCard)
                .background(AppTheme.colors.card),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (state.rows.isEmpty() && !state.loading) {
                item {
                    Text(
                        str(R.string.p_no_events_yet_reproduce_the_issue),
                        style = OkType.body,
                        color = AppTheme.colors.secondaryLabel,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
            }
            items(state.rows) { e -> LogRow(e, clock.format(Date(e.atMillis)), day.format(Date(e.atMillis))) }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
        ) {
            OkSoftButton(str(R.string.p_refresh), viewModel::refresh, Modifier.weight(1f).tourTarget("diag.refresh"))
            OkSoftButton(
                str(R.string.p_copy),
                { clipboard.setText(AnnotatedString(viewModel.exportText())) },
                Modifier.weight(1f).tourTarget("diag.copy"),
            )
        }
    }
}

/** "Collect a log": what is kept, and the switch for it. */
@Composable
private fun CollectRow(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val dark = AppTheme.colors.dark
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.listCard)
            .background(AppTheme.colors.card)
            .heightIn(min = 78.dp)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Hue.NEUTRAL.fill(dark)),
        ) {
            Icon(OkIcons.Log, contentDescription = null, tint = Hue.NEUTRAL.ink(dark), modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                str(R.string.px_collect_a_log),
                style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                str(R.string.px_errors_and_actions_never_places),
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        CupertinoSwitch(checked = enabled, onCheckedChange = onChange)
    }
}

/** One source of the log to choose: navy when chosen, white with a thin edge otherwise. */
@Composable
private fun SourceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = LOG_TEXT.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        color = if (selected) AppTheme.colors.groupedBackground else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .clip(CHIP)
            .background(if (selected) MaterialTheme.colorScheme.onBackground else AppTheme.colors.card)
            .then(if (selected) Modifier else Modifier.border(1.5.dp, AppTheme.colors.strongLine, CHIP))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp)
            .wrapContentHeight(),
    )
}

/** One line of the log: an edge in the colour of how bad it is, the time, then what happened and where. */
@Composable
private fun LogRow(row: DiagRow, time: String, day: String) {
    val edge = when (row.level) {
        DiagLevel.ERROR -> EDGE_BAD
        DiagLevel.WARN -> EDGE_WARN
        DiagLevel.INFO -> AppTheme.colors.strongLine
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(edge))
        Text(
            time,
            style = LOG_TEXT,
            fontWeight = FontWeight.SemiBold,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp).width(TIME_WIDTH),
        )
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text("[${row.tag}] ${row.message}", style = LOG_TEXT, color = MaterialTheme.colorScheme.onBackground)
            Text("$day · ${row.where}", style = OkType.small, color = AppTheme.colors.secondaryLabel)
        }
    }
}

private val CHIP = RoundedCornerShape(16.dp)
private val LOG_TEXT = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Normal)
private val TIME_WIDTH = 86.dp
private val EDGE_WARN = Color(0xFFFFB01F)
private val EDGE_BAD = Color(0xFFE0463A)
