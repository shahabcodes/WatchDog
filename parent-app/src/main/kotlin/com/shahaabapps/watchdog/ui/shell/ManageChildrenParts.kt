package com.shahaabapps.watchdog.ui.shell

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkButton
import com.shahaabapps.core.ui.components.OkDangerButton
import com.shahaabapps.core.ui.components.OkField
import com.shahaabapps.core.ui.components.OkSheet
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.components.OkToasts
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.dashboard.ReconnectState
import com.shahaabapps.watchdog.widget.ChildMapWidgetReceiver
import com.shahaabapps.watchdog.widget.RecentAppsWidgetReceiver
import com.shahaabapps.watchdog.widget.RequestsWidgetReceiver
import com.shahaabapps.watchdog.widget.Widgets

/** What "Bring rules back" does for one device. */
internal class RestoreActions(
    /** A code was read by the camera. */
    val onScanned: (String) -> Unit,
    /** Opens the photo picker for a screenshot of the code. */
    val onPickScreenshot: () -> Unit,
    /** Stops a restore that is waiting for the other parents. */
    val onStop: () -> Unit,
    /** Forgets the last result, so the code can be scanned again. */
    val onClear: () -> Unit,
)

/**
 * "Bring rules back": scan the code on the reinstalled Okiddo Kids, or pick a screenshot of it.
 * While a restore waits for the other parents ([waiting]) the page says so and offers "Stop it".
 */
@Composable
internal fun RestorePage(childName: String, waiting: Boolean, state: ReconnectState, actions: RestoreActions, onBack: () -> Unit) {
    val fresh = state as? ReconnectState.Success
    // A full page over Family: no Menu button on it.
    HideMenu()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.p_bring_rules_back), onBack = onBack)
        when {
            waiting || (fresh != null && fresh.waitMinutes > 0) -> RestoreWaiting(childName, fresh?.waitMinutes ?: 0, actions.onStop)
            fresh != null -> RestoreDone(onDone = { actions.onClear(); onBack() })
            state is ReconnectState.Working -> RestoreWorking()
            else -> RestoreScan(childName, (state as? ReconnectState.Error)?.message, actions)
        }
    }
}

/** The camera on the code, with the screenshot way under it. A code that did not work is said, and can be tried again. */
@Composable
private fun RestoreScan(childName: String, error: String?, actions: RestoreActions) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> hasCamera = granted }
    LaunchedEffect(Unit) { if (!hasCamera) askCamera.launch(Manifest.permission.CAMERA) }
    // The scanner reads one code and stops; each try gets a new one.
    var attempt by remember { mutableIntStateOf(0) }
    PinnedPage(
        horizontalAlignment = Alignment.CenterHorizontally,
        bottom = { OkSoftButton(str(R.string.p_pick_a_screenshot_of_the_code), actions.onPickScreenshot) },
    ) {
        BigIcon(OkIcons.Refresh)
        val named = childName.isNotBlank()
        PageTitle(if (named) str(R.string.px_scan_the_code_on_x_s_phone, childName) else str(R.string.px_scan_the_code_on_their_phone))
        PageLine(str(R.string.py_on_that_phone_open_okiddo_kids))
        if (error != null) {
            Text(error, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center)
            OkSoftButton(str(R.string.py_scan_again), { attempt++; actions.onClear() })
        } else {
            key(attempt) {
                QrScanner(
                    hasCamera = hasCamera,
                    onRequestPermission = { askCamera.launch(Manifest.permission.CAMERA) },
                    onDecoded = actions.onScanned,
                )
            }
        }
    }
}

@Composable
private fun RestoreWorking() {
    PinnedPage(horizontalAlignment = Alignment.CenterHorizontally, bottom = { }) {
        BigIcon(OkIcons.Refresh)
        PageTitle(str(R.string.p_restoring))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppLoader(size = 22.dp)
            Text(str(R.string.p_handing_this_childs_data_back_to).trim(), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        }
    }
}

/** Another parent also looks after this child: the restore waits, and either parent can stop it. */
@Composable
private fun RestoreWaiting(childName: String, minutes: Int, onStop: () -> Unit) {
    PinnedPage(
        horizontalAlignment = Alignment.CenterHorizontally,
        bottom = { OkDangerButton(str(R.string.py_stop_it), onStop) },
    ) {
        BigIcon(OkIcons.Clock)
        // The minutes are only known right after the scan; later the page just says it is waiting.
        PageTitle(if (minutes > 0) str(R.string.py_waiting_about_x_minutes, minutes) else str(R.string.p_restore_waiting))
        PageLine(str(R.string.py_another_parent_also_looks_after, childName.ifBlank { str(R.string.pc_the_child) }))
        PageLine(str(R.string.py_keep_okiddo_kids_open_on_that_phone))
    }
}

@Composable
private fun RestoreDone(onDone: () -> Unit) {
    PinnedPage(
        horizontalAlignment = Alignment.CenterHorizontally,
        bottom = { CupertinoPrimaryButton(str(R.string.p_done), onDone) },
    ) {
        BigIcon(OkIcons.Check)
        PageTitle(restoreDoneTitle(0))
        PageLine(restoreDoneMessage(0))
    }
}

/** The picture at the top of a centred page: an icon on its tinted square. */
@Composable
internal fun BigIcon(icon: ImageVector) {
    val dark = AppTheme.colors.dark
    val hue = hueOf(icon)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.padding(top = 10.dp).size(76.dp).clip(RoundedCornerShape(24.dp)).background(hue.fill(dark)),
    ) {
        Icon(icon, contentDescription = null, tint = hue.ink(dark), modifier = Modifier.size(38.dp))
    }
}

/** A centred page's title: 28 sp. */
@Composable
internal fun PageTitle(text: String) {
    Text(
        text,
        style = OkType.headline.copy(fontSize = 28.sp, lineHeight = 31.sp),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
}

/** A centred line in second text under a page's title. */
@Composable
internal fun PageLine(text: String) {
    Text(text, style = OkType.body, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
}

/** "Rename Leo": a sheet with the name and Save. [onSave] reports back null on success, else why not. */
@Composable
internal fun RenameChildDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (name: String, done: (String?) -> Unit) -> Unit,
) {
    var newName by remember { mutableStateOf(initialName) }
    var renameError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val title = if (initialName.isBlank()) str(R.string.p_rename_child) else str(R.string.px_rename_x, initialName)
    OkSheet(title, onDismiss) {
        OkField(str(R.string.p_name), newName, { newName = it.take(NAME_MOST) }, isError = renameError != null)
        renameError?.let {
            Text(it, style = OkType.small, color = AppTheme.colors.destructive, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(16.dp))
        CupertinoPrimaryButton(
            text = str(R.string.p_save),
            enabled = newName.isNotBlank(),
            onClick = {
                onSave(newName) { err ->
                    if (err == null) {
                        // Widgets show the name too: refresh them now, not at the next timed refresh.
                        Widgets.childRenamed(context)
                        onDismiss()
                    } else {
                        renameError = err
                    }
                }
            },
        )
    }
}

/** "Leo's picture": where it shows, the button that opens the picture page, and the photo deleted. */
@Composable
internal fun PictureSheet(
    childName: String,
    hasPhoto: Boolean,
    onChoose: () -> Unit,
    onDeletePhoto: () -> Unit,
    onDismiss: () -> Unit,
) {
    OkSheet(str(R.string.p_x_s_picture, childName), onDismiss) {
        Text(str(R.string.px_it_shows_on_the_map_on_cards_in), style = OkType.body, color = AppTheme.colors.secondaryLabel)
        Spacer(Modifier.height(16.dp))
        OkButton(
            str(if (hasPhoto) R.string.py_change_picture else R.string.py_choose_a_picture),
            onClick = onChoose,
            icon = OkIcons.Picture,
        )
        if (hasPhoto) {
            Spacer(Modifier.height(10.dp))
            OkDangerButton(str(R.string.px_delete_picture), onDeletePhoto)
        }
        Text(
            str(R.string.px_deleting_removes_it_for_every),
            style = OkType.small.copy(fontSize = 14.5.sp, lineHeight = 19.sp),
            color = AppTheme.colors.secondaryLabel,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }
}

/** One home screen widget on the Widgets page: what it is called, what it shows, and the words on its button. */
private class WidgetChoice(val icon: ImageVector, val name: Int, val shows: Int, val add: Int, val receiver: Class<*>)

private val WIDGET_CHOICES = listOf(
    WidgetChoice(
        OkIcons.Ask, R.string.py_widget_asks, R.string.py_widget_asks_shows, R.string.py_add_the_asks_widget,
        RequestsWidgetReceiver::class.java,
    ),
    WidgetChoice(
        OkIcons.Map, R.string.py_widget_map, R.string.py_widget_map_shows, R.string.py_add_the_map_widget,
        ChildMapWidgetReceiver::class.java,
    ),
    WidgetChoice(
        OkIcons.Grid, R.string.py_widget_new_apps, R.string.py_widget_new_apps_shows, R.string.py_add_the_new_apps_widget,
        RecentAppsWidgetReceiver::class.java,
    ),
)

/** Asks the phone's home screen to place [receiver]'s widget; the home screen shows its own "Add" question, and a note says what to do. */
private fun addWidget(context: Context, receiver: Class<*>) {
    val asked = AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, receiver), null, null)
    if (asked) OkToasts.show(str(R.string.qu_drop_it_on_your_home_screen))
}

/**
 * "Home screen widgets": the three widgets, each with the button that asks the home screen to place it.
 * On a home screen that cannot be asked, the buttons are left out and the page says how to add one by hand.
 */
@Composable
internal fun WidgetsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val canAdd = remember { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
    val look by widgetLook(context)
    HideMenu()
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.py_home_screen_widgets), onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        ) {
            WIDGET_CHOICES.forEach { widget ->
                WidgetCard(widget, look)
                if (canAdd) OkSoftButton(str(widget.add), { addWidget(context, widget.receiver) })
            }
            if (!canAdd) PageLine(str(R.string.py_to_add_one_hold_an_empty_spot))
        }
    }
}

/** The widget as it would look now; what it is in words until that is known. */
@Composable
private fun WidgetCard(widget: WidgetChoice, look: WidgetLook?) {
    val child = look?.located
    when {
        look != null && widget.receiver == RequestsWidgetReceiver::class.java -> AsksPreview(look.snapshot.requests)
        look != null && widget.receiver == RecentAppsWidgetReceiver::class.java -> NewAppsPreview(look.snapshot.apps)
        child != null && widget.receiver == ChildMapWidgetReceiver::class.java -> MapPreview(child, look.map)
        else -> FamilyGroup(divided = false) { FamilyFactRow(widget.icon, str(widget.name), str(widget.shows)) }
    }
}

/** The longest name a child can be given. */
private const val NAME_MOST = 60
