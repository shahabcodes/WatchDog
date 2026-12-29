package com.shahaabapps.watchdog.feature.find

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.components.AppIcon
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkSoftButton
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.IconEmpty

private const val MAX_FOUND = 9
private val FIELD_TEXT = OkType.body.copy(fontSize = 17.sp)
private val LIST_SHAPE = RoundedCornerShape(26.dp)

/**
 * "Find anything": type a word, or pick from what is often looked for, and go
 * straight to the page. Things about a child open for [childName], the child the
 * Menu was opened for. Part of an app's name finds that app on each device that has it.
 */
@Composable
internal fun FindScreen(
    childName: String,
    onBack: () -> Unit,
    onOpen: (FindTarget) -> Unit,
    viewModel: FindViewModel = hiltViewModel(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val items = remember(childName) { findItems(childName) }
    val found = remember(query, items) { hunt(query, items).take(MAX_FOUND) }
    val phones by viewModel.phones.collectAsStateWithLifecycle()
    val apps = remember(query, phones) { huntApps(query, phones.orEmpty()) }
    Column(Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground).imePadding()) {
        GuardianHeader(title = str(R.string.find_anything), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "field") { FindField(query) { query = it } }
            if (query.isBlank()) {
                item(key = "often-title") { Heading(str(R.string.find_often)) }
                item(key = "often") { FoundCard(items.filter { it.often }, onOpen) }
            } else {
                foundItems(found, apps, appsLoaded = phones != null, onOpen = onOpen)
            }
        }
    }
}

/** What was found: the pages, then the apps. "Nothing" waits for the apps, which may still hold the answer. */
private fun LazyListScope.foundItems(found: List<FindItem>, apps: List<FoundApp>, appsLoaded: Boolean, onOpen: (FindTarget) -> Unit) {
    if (found.isEmpty() && apps.isEmpty()) {
        if (appsLoaded) item(key = "none") { NothingFound(onOpen) }
        return
    }
    if (found.isNotEmpty()) item(key = "found") { FoundCard(found, onOpen) }
    if (apps.isNotEmpty()) {
        item(key = "apps-title") { Heading(str(R.string.p_apps)) }
        item(key = "apps") { AppsCard(apps, onOpen) }
    }
}

@Composable
private fun NothingFound(onOpen: (FindTarget) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        IconEmpty(OkIcons.Stars, str(R.string.find_nothing), str(R.string.find_try_one_word))
        OkSoftButton(str(R.string.find_open_the_guide), onClick = { onOpen(FindTarget.Page("guide")) })
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = OkType.label.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = OkWeight.Title),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

@Composable
private fun FindField(value: String, onChange: (String) -> Unit) {
    val label = str(R.string.find_anything)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(AppTheme.colors.card)
            .padding(horizontal = 16.dp),
    ) {
        Icon(OkIcons.Search, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(22.dp))
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            if (value.isEmpty()) {
                Text(str(R.string.find_what_do_you_want), style = FIELD_TEXT, color = AppTheme.colors.secondaryLabel)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = FIELD_TEXT.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Start),
                cursorBrush = SolidColor(AppTheme.colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}

@Composable
private fun FoundCard(items: List<FindItem>, onOpen: (FindTarget) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(LIST_SHAPE).background(AppTheme.colors.card)) {
        items.forEachIndexed { i, item ->
            FoundRow(item.title, item.detail, last = i == items.lastIndex, onClick = { onOpen(item.target) }) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(AppTheme.colors.accent.copy(alpha = 0.12f)),
                ) {
                    Icon(item.icon, contentDescription = null, tint = AppTheme.colors.accent, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/** "Leo's phone", or "Leo · Pixel 7a" when the child has more than one device: each counts its own time. */
private fun whereLine(app: FoundApp): String =
    if (app.device.isEmpty()) str(R.string.find_x_s_phone, app.kidName) else str(R.string.pn_find_child_device, app.kidName, app.device)

/** The apps found by name. A tap opens that app's rule page on that device's Apps list. */
@Composable
private fun AppsCard(apps: List<FoundApp>, onOpen: (FindTarget) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(LIST_SHAPE).background(AppTheme.colors.card)) {
        apps.forEachIndexed { i, app ->
            // The same route a blocked-app alert opens: that device's Apps list, on this app's rule page.
            val route = "screentime/${app.phoneId}?app=${Uri.encode(app.packageName)}"
            FoundRow(
                title = app.label,
                detail = whereLine(app),
                last = i == apps.lastIndex,
                onClick = { onOpen(FindTarget.Page(route)) },
            ) {
                AppIcon(app.icon, app.label)
            }
        }
    }
}

/** One found row: a picture, two lines and an arrow, with a line under it unless it is the [last]. */
@Composable
private fun FoundRow(title: String, detail: String, last: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 66.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        picture()
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = OkType.label.copy(fontSize = 16.5.sp, lineHeight = 21.sp), color = MaterialTheme.colorScheme.onSurface)
            Text(
                detail,
                style = OkType.small.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
                color = AppTheme.colors.secondaryLabel,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Icon(OkIcons.Next, contentDescription = null, tint = AppTheme.colors.secondaryLabel, modifier = Modifier.size(18.dp))
    }
    if (!last) {
        Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(1.dp).background(AppTheme.colors.separator.copy(alpha = 0.6f)))
    }
}
